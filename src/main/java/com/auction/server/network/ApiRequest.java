package com.auction.server.network;

public class ApiRequest {
    private String requestId;
    private String action;
    private String data;

    public ApiRequest() {
    }

    public ApiRequest(String action, String data) {
        this.action = action;
        this.data = data;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getAction() {
        return action;
    }

    public String getData() {
        return data;
    }
}