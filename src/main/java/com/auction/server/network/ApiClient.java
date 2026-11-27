package com.auction.server.network;

import com.auction.client.microservice.ServiceOperationException;
import com.google.gson.Gson;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class ApiClient {
    private static ApiClient instance;

    private final Gson gson = new Gson();
    private final ConcurrentHashMap<String, PendingResponse> pendingResponses = new ConcurrentHashMap<>();

    private ApiClient() {}

    public static synchronized ApiClient getInstance() {
        if (instance == null) {
            instance = new ApiClient();
        }
        return instance;
    }

    public ApiResponse request(ApiRequest request) throws ServiceOperationException {
        String requestId = UUID.randomUUID().toString();
        request.setRequestId(requestId);

        PendingResponse pending = new PendingResponse();
        pendingResponses.put(requestId, pending);

        boolean sent = ClientSocket.getInstance().sendMessage("API:" + gson.toJson(request));
        if (!sent) {
            pendingResponses.remove(requestId);
            throw new ServiceOperationException("Chưa kết nối tới server.");
        }

        try {
            if (!pending.latch.await(15, TimeUnit.SECONDS)) {
                throw new ServiceOperationException("Server không phản hồi.");
            }
            return pending.response;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceOperationException("Request bị gián đoạn.", e);
        } finally {
            pendingResponses.remove(requestId);
        }
    }

    public void complete(ApiResponse response) {
        if (response == null) {
            return;
        }

        String reqId = response.getRequestId();
        PendingResponse pending = (reqId != null) ? pendingResponses.get(reqId) : null;

        if (pending == null && "unknown".equals(reqId) && pendingResponses.size() == 1) {
            pending = pendingResponses.values().iterator().next();
        }

        if (pending != null) {
            pending.response = response;
            pending.latch.countDown();
        } else {
            System.err.println("Unmatched API_RESPONSE (requestId=" + reqId + "): " + response.getMessage());
        }
    }

    public void failAllPending(String reason) {
        for (PendingResponse pending : pendingResponses.values()) {
            if (pending.response == null) {
                pending.response = new ApiResponse(null, false, reason, null);
                pending.latch.countDown();
            }
        }
    }

    private static class PendingResponse {
        private final CountDownLatch latch = new CountDownLatch(1);
        private ApiResponse response;
    }
}