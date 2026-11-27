package com.auction.server.network;

import com.google.gson.Gson;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiResponseTest {

    @Test
    @DisplayName("Constructor mặc định khởi tạo các trường về null và success là false")
    void defaultConstructor_initializesDefaultValues() {
        ApiResponse response = new ApiResponse();

        assertNull(response.getRequestId());
        assertFalse(response.isSuccess());
        assertNull(response.getMessage());
        assertNull(response.getData());
    }

    @Test
    @DisplayName("Constructor đầy đủ tham số lưu đúng phản hồi thành công")
    void parameterizedConstructor_storesSuccessResponseCorrectly() {
        String requestId = "req-200";
        String message = "Đặt giá thành công";
        String data = "{\"currentBid\":1500000}";

        ApiResponse response = new ApiResponse(requestId, true, message, data);

        assertEquals(requestId, response.getRequestId());
        assertTrue(response.isSuccess());
        assertEquals(message, response.getMessage());
        assertEquals(data, response.getData());
    }

    @Test
    @DisplayName("Constructor đầy đủ tham số lưu đúng phản hồi thất bại và dữ liệu null")
    void parameterizedConstructor_storesFailureResponseCorrectly() {
        String requestId = "req-400";
        String message = "Số dư tài khoản không đủ";

        ApiResponse response = new ApiResponse(requestId, false, message, null);

        assertEquals(requestId, response.getRequestId());
        assertFalse(response.isSuccess());
        assertEquals(message, response.getMessage());
        assertNull(response.getData());
    }

    @Test
    @DisplayName("Chuyển đổi JSON hai chiều qua Gson giữ nguyên toàn bộ trạng thái và dữ liệu")
    void gsonSerializationAndDeserialization_preservesAllFields() {
        Gson gson = new Gson();
        ApiResponse original = new ApiResponse("req-555", true, "OK", "{\"auctionId\":42}");

        String json = gson.toJson(original);
        ApiResponse restored = gson.fromJson(json, ApiResponse.class);

        assertNotNull(restored);
        assertEquals("req-555", restored.getRequestId());
        assertTrue(restored.isSuccess());
        assertEquals("OK", restored.getMessage());
        assertEquals("{\"auctionId\":42}", restored.getData());
    }
}