package com.auction.server.network;

import com.auction.client.microservice.ServiceOperationException;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ApiClientTest {

    private ApiClient apiClient;
    private Gson gson;

    @BeforeEach
    void setUp() throws Exception {
        apiClient = ApiClient.getInstance();
        gson = new Gson();
        getPendingResponsesMap().clear();
    }

    @SuppressWarnings("unchecked")
    private ConcurrentHashMap<String, Object> getPendingResponsesMap() throws Exception {
        Field field = ApiClient.class.getDeclaredField("pendingResponses");
        field.setAccessible(true);
        return (ConcurrentHashMap<String, Object>) field.get(apiClient);
    }

    private Object createPendingEntry(String requestId) throws Exception {
        Class<?> pendingClass = Class.forName("com.auction.server.network.ApiClient$PendingResponse");
        Constructor<?> ctor = pendingClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object pending = ctor.newInstance();
        getPendingResponsesMap().put(requestId, pending);
        return pending;
    }

    private CountDownLatch extractLatch(Object pending) throws Exception {
        Field latchField = pending.getClass().getDeclaredField("latch");
        latchField.setAccessible(true);
        return (CountDownLatch) latchField.get(pending);
    }

    private ApiResponse extractResponse(Object pending) throws Exception {
        Field responseField = pending.getClass().getDeclaredField("response");
        responseField.setAccessible(true);
        return (ApiResponse) responseField.get(pending);
    }

    @Nested
    class SingletonTests {

        @Test
        @DisplayName("Constructor phải là private để đảm bảo mẫu Singleton")
        void constructor_isPrivate() throws Exception {
            Constructor<ApiClient> constructor = ApiClient.class.getDeclaredConstructor();
            assertTrue(Modifier.isPrivate(constructor.getModifiers()));
            assertEquals(0, ApiClient.class.getConstructors().length);
        }

        @Test
        @DisplayName("getInstance luôn trả về cùng một thể hiện duy nhất trên nhiều luồng")
        void getInstance_returnsSameInstanceAcrossThreads() throws Exception {
            int threadCount = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            List<Callable<ApiClient>> tasks = new ArrayList<>();
            for (int i = 0; i < threadCount; i++) {
                tasks.add(ApiClient::getInstance);
            }

            List<Future<ApiClient>> futures = executor.invokeAll(tasks);
            executor.shutdown();

            ApiClient first = ApiClient.getInstance();
            assertNotNull(first);
            for (Future<ApiClient> future : futures) {
                assertSame(first, future.get(2, TimeUnit.SECONDS));
            }
        }
    }

    @Nested
    class RequestHandlingTests {

        @Test
        @DisplayName("request gán UUID cho requestId, báo lỗi khi chưa kết nối và dọn dẹp pendingResponses")
        void request_assignsRequestIdAndCleansUpWhenDisconnected() throws Exception {
            ApiRequest req = gson.fromJson("{}", ApiRequest.class);

            try {
                apiClient.request(req);
            } catch (ServiceOperationException ex) {
                assertEquals("Chưa kết nối tới server.", ex.getMessage());
            }

            JsonObject json = gson.toJsonTree(req).getAsJsonObject();
            assertTrue(json.has("requestId"));
            String assignedId = json.get("requestId").getAsString();
            assertNotNull(assignedId);
            assertFalse(assignedId.isBlank());
            assertTrue(getPendingResponsesMap().isEmpty());
        }

        @Test
        @DisplayName("request khi bị ngắt luồng sẽ giữ cờ interrupt và ném ServiceOperationException")
        void request_whenInterrupted_restoresInterruptFlagAndThrows() throws Exception {
            ApiRequest req = gson.fromJson("{}", ApiRequest.class);
            Thread.currentThread().interrupt();

            try {
                assertThrows(ServiceOperationException.class, () -> apiClient.request(req));
            } finally {
                Thread.interrupted();
            }

            assertTrue(getPendingResponsesMap().isEmpty());
        }
    }

    @Nested
    class CompleteResponseTests {

        @Test
        @DisplayName("complete giải phóng CountDownLatch và gắn đúng ApiResponse tương ứng requestId")
        void complete_setsResponseAndCountsDownLatch() throws Exception {
            String reqId = "req-test-25020530";
            Object pending = createPendingEntry(reqId);
            CountDownLatch latch = extractLatch(pending);
            assertEquals(1L, latch.getCount());

            ApiResponse expectedResponse = gson.fromJson("{\"requestId\":\"" + reqId + "\"}", ApiResponse.class);
            apiClient.complete(expectedResponse);

            assertTrue(latch.await(1, TimeUnit.SECONDS));
            assertEquals(0L, latch.getCount());
            assertSame(expectedResponse, extractResponse(pending));
        }

        @Test
        @DisplayName("complete bỏ qua an toàn khi nhận response có requestId không tồn tại")
        void complete_ignoresUnknownRequestId() {
            ApiResponse unknownResponse = gson.fromJson("{\"requestId\":\"unknown-id\"}", ApiResponse.class);
            assertDoesNotThrow(() -> apiClient.complete(unknownResponse));
        }

        @Test
        @DisplayName("complete bỏ qua an toàn khi truyền vào response null")
        void complete_ignoresNullResponseSafely() {
            assertDoesNotThrow(() -> apiClient.complete(null));
        }

        @Test
        @DisplayName("failAllPending đánh dấu thất bại cho toàn bộ request đang chờ")
        void failAllPending_failsAllWaitingRequests() throws Exception {
            Object pending = createPendingEntry("req-fail-1");
            CountDownLatch latch = extractLatch(pending);

            apiClient.failAllPending("Mất kết nối tới server.");

            assertTrue(latch.await(1, TimeUnit.SECONDS));
            ApiResponse response = extractResponse(pending);
            assertNotNull(response);
            assertFalse(response.isSuccess());
            assertEquals("Mất kết nối tới server.", response.getMessage());
        }
    }
}