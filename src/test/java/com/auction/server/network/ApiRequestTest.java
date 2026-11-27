package com.auction.server.network;

import com.google.gson.Gson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiRequestTest {

    @Test
    @DisplayName("Constructor mặc định khởi tạo các trường ở trạng thái null")
    void defaultConstructor_initializesFieldsAsNull() {
        ApiRequest request = new ApiRequest();

        assertNull(request.getRequestId());
        assertNull(request.getAction());
        assertNull(request.getData());
    }

    @Test
    @DisplayName("Constructor có tham số gán đúng action và data, giữ requestId là null")
    void parameterizedConstructor_setsActionAndData() {
        String action = "PLACE_BID";
        String data = "{\"itemId\":42,\"amount\":1500000}";

        ApiRequest request = new ApiRequest(action, data);

        assertEquals(action, request.getAction());
        assertEquals(data, request.getData());
        assertNull(request.getRequestId());
    }

    @Test
    @DisplayName("setRequestId cập nhật và ghi đè đúng giá trị requestId")
    void setRequestId_updatesAndOverwritesValue() {
        ApiRequest request = new ApiRequest("GET_AUCTION", "{\"id\":10}");

        request.setRequestId("req-001");
        assertEquals("req-001", request.getRequestId());

        request.setRequestId("req-002");
        assertEquals("req-002", request.getRequestId());

        request.setRequestId(null);
        assertNull(request.getRequestId());
    }

    @Test
    @DisplayName("Chấp nhận dữ liệu rỗng hoặc null mà không ném ngoại lệ")
    void constructorAndSetter_handleNullAndEmptyValues() {
        ApiRequest emptyRequest = new ApiRequest("", null);
        emptyRequest.setRequestId("");

        assertEquals("", emptyRequest.getRequestId());
        assertEquals("", emptyRequest.getAction());
        assertNull(emptyRequest.getData());
    }

    @Test
    @DisplayName("Tương thích chuyển đổi JSON hai chiều qua Gson")
    void gsonSerializationAndDeserialization_preservesAllFields() {
        Gson gson = new Gson();
        ApiRequest original = new ApiRequest("LOGIN", "{\"username\":\"dat\"}");
        original.setRequestId("uuid-999");

        String json = gson.toJson(original);
        ApiRequest restored = gson.fromJson(json, ApiRequest.class);

        assertNotNull(restored);
        assertEquals("uuid-999", restored.getRequestId());
        assertEquals("LOGIN", restored.getAction());
        assertEquals("{\"username\":\"dat\"}", restored.getData());
    }
}