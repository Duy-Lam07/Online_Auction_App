package com.auction.server.network;

public class ApiResponse {
    private String requestId;
    private boolean success;
    private String message;
    private String data;

    public ApiResponse() {
    }

    public ApiResponse(String requestId, boolean success, String message, String data) {
        this.requestId = requestId;
        this.success = success;
        this.message = message;
        this.data = data;
    }

    public String getRequestId() {
        return requestId;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public String getData() {
        return data;
    }
}