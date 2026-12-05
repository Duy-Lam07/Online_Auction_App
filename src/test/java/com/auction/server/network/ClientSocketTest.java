package com.auction.server.network;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class ClientSocketTest {

    private Gson gson;

    @BeforeEach
    void setUp() throws Exception {
        ClientSocket.resetInstance();
        gson = new Gson();
        getPendingResponsesMap().clear();
    }

    @AfterEach
    void tearDown() throws Exception {
        ClientSocket.resetInstance();
        getPendingResponsesMap().clear();
    }

    @SuppressWarnings("unchecked")
    private ConcurrentHashMap<String, Object> getPendingResponsesMap() throws Exception {
        Field field = ApiClient.class.getDeclaredField("pendingResponses");
        field.setAccessible(true);
        return (ConcurrentHashMap<String, Object>) field.get(ApiClient.getInstance());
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

    @SuppressWarnings("unchecked")
    private List<Consumer<String>> getListenersList(ClientSocket clientSocket) throws Exception {
        Field field = ClientSocket.class.getDeclaredField("listeners");
        field.setAccessible(true);
        return (List<Consumer<String>>) field.get(clientSocket);
    }

    @Nested
    class SingletonAndLifecycleTests {

        @Test
        @DisplayName("Constructor phải là private để đảm bảo mẫu Singleton")
        void constructor_isPrivate() throws Exception {
            Constructor<ClientSocket> constructor = ClientSocket.class.getDeclaredConstructor();
            assertTrue(Modifier.isPrivate(constructor.getModifiers()));
            assertEquals(0, ClientSocket.class.getConstructors().length);
        }

        @Test
        @DisplayName("getInstance trả về cùng một thể hiện và resetInstance tạo lại thể hiện mới")
        void getInstance_andResetInstance_manageSingletonLifecycle() {
            ClientSocket first = ClientSocket.getInstance();
            ClientSocket second = ClientSocket.getInstance();
            assertSame(first, second);

            ClientSocket.resetInstance();
            assertFalse(first.isConnected());

            ClientSocket third = ClientSocket.getInstance();
            assertNotNull(third);
            assertNotSame(first, third);
        }

        @Test
        @DisplayName("sendMessage trả về false khi chưa gọi connect để khởi tạo socket")
        void sendMessage_returnsFalseWhenSocketNotInitialized() {
            ClientSocket clientSocket = ClientSocket.getInstance();
            assertFalse(clientSocket.sendMessage("TEST_MESSAGE"));
        }
    }

    @Nested
    class ListenerManagementTests {

        @Test
        @DisplayName("addMessageListener và removeMessageListener thêm và xóa đúng listener")
        void addAndRemoveMessageListener_updatesInternalList() throws Exception {
            ClientSocket clientSocket = ClientSocket.getInstance();
            Consumer<String> listener1 = msg -> {};
            Consumer<String> listener2 = msg -> {};

            clientSocket.addMessageListener(listener1);
            clientSocket.addMessageListener(listener2);
            assertEquals(2, getListenersList(clientSocket).size());

            clientSocket.removeMessageListener(listener1);
            assertEquals(1, getListenersList(clientSocket).size());
            assertSame(listener2, getListenersList(clientSocket).get(0));

            assertDoesNotThrow(() -> clientSocket.removeMessageListener(listener1));
        }
    }

    @Nested
    class SocketCommunicationTests {

        @Test
        @DisplayName("connect đặt isConnected thành false khi không kết nối được tới cổng server")
        void connect_setsConnectedFalseWhenServerUnreachable() throws Exception {
            int unusedPort;
            try (ServerSocket tempSocket = new ServerSocket(0)) {
                unusedPort = tempSocket.getLocalPort();
            }

            ClientSocket clientSocket = ClientSocket.getInstance();
            clientSocket.connect("127.0.0.1", unusedPort);

            assertFalse(clientSocket.isConnected());
            assertFalse(clientSocket.sendMessage("PING"));
        }

        @Test
        @DisplayName("connect, sendMessage, nhận API_RESPONSE và close hoạt động đúng qua Socket cục bộ")
        void fullSocketRoundTrip_sendsMessageReceivesApiResponseAndCloses() throws Exception {
            ExecutorService serverExecutor = Executors.newSingleThreadExecutor();
            try (ServerSocket serverSocket = new ServerSocket(0)) {
                int port = serverSocket.getLocalPort();
                String reqId = "req-socket-101";
                Object pending = createPendingEntry(reqId);
                CountDownLatch responseLatch = extractLatch(pending);

                Future<String> serverReceivedFuture = serverExecutor.submit(() -> {
                    try (Socket accepted = serverSocket.accept();
                         BufferedReader serverIn = new BufferedReader(new InputStreamReader(accepted.getInputStream()));
                         PrintWriter serverOut = new PrintWriter(accepted.getOutputStream(), true)) {
                        String incoming = serverIn.readLine();
                        ApiResponse apiResp = new ApiResponse(reqId, true, "OK", "{\"bid\":500000}");
                        serverOut.println("API_RESPONSE:" + gson.toJson(apiResp));
                        return incoming;
                    }
                });

                ClientSocket clientSocket = ClientSocket.getInstance();
                clientSocket.connect("127.0.0.1", port);

                assertTrue(clientSocket.isConnected());
                assertTrue(clientSocket.sendMessage("HELLO_SERVER"));

                String receivedByServer = serverReceivedFuture.get(2, TimeUnit.SECONDS);
                assertEquals("HELLO_SERVER", receivedByServer);

                assertTrue(responseLatch.await(2, TimeUnit.SECONDS));
                ApiResponse completed = extractResponse(pending);
                assertNotNull(completed);
                assertEquals(reqId, completed.getRequestId());
                assertTrue(completed.isSuccess());
                assertEquals("{\"bid\":500000}", completed.getData());

                clientSocket.close();
                assertFalse(clientSocket.isConnected());
                assertFalse(clientSocket.sendMessage("AFTER_CLOSE"));
            } finally {
                serverExecutor.shutdownNow();
            }
        }

        @Test
        @DisplayName("resetInstance không bị deadlock khi listenerThread đang chờ dữ liệu từ server")
        void resetInstance_whileListenerBlockedInReadLine_doesNotDeadlock() throws Exception {
            CountDownLatch serverAccepted = new CountDownLatch(1);
            CountDownLatch releaseServer = new CountDownLatch(1);
            ExecutorService serverExecutor = Executors.newSingleThreadExecutor();

            try (ServerSocket serverSocket = new ServerSocket(0)) {
                int port = serverSocket.getLocalPort();
                Future<?> serverFuture = serverExecutor.submit(() -> {
                    try (Socket accepted = serverSocket.accept()) {
                        serverAccepted.countDown();
                        releaseServer.await(5, TimeUnit.SECONDS);
                    } catch (Exception ignored) {
                    }
                });

                ClientSocket clientSocket = ClientSocket.getInstance();
                clientSocket.connect("localhost", port);

                assertTrue(serverAccepted.await(2, TimeUnit.SECONDS));
                assertTrue(clientSocket.isConnectedTo("localhost", port));

                // Đợi listenerThread vào trạng thái blocked trên readLine() rồi gọi resetInstance() trên thread riêng
                Thread.sleep(100);
                ExecutorService resetExec = Executors.newSingleThreadExecutor();
                try {
                    Future<?> closeTask = resetExec.submit(ClientSocket::resetInstance);
                    closeTask.get(2, TimeUnit.SECONDS);
                } finally {
                    resetExec.shutdownNow();
                }

                assertFalse(clientSocket.isConnected());
                releaseServer.countDown();
                serverFuture.get(2, TimeUnit.SECONDS);
            } finally {
                releaseServer.countDown();
                serverExecutor.shutdownNow();
            }
        }
    }
}