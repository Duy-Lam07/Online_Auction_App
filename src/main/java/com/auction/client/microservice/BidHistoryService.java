package com.auction.client.microservice;

import com.auction.common.dto.BidHistoryPoint;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

public class BidHistoryService {
    private final ApiClient apiClient = ApiClient.getInstance();
    private final Gson gson = new Gson();

    public List<BidHistoryPoint> getBidHistory(String auctionId) {
        if (auctionId == null || auctionId.isBlank()) {
            return Collections.emptyList();
        }

        try {
            ApiResponse response = apiClient.request(new ApiRequest(
                    "GET_BID_HISTORY",
                    gson.toJson(new BidHistoryPayload(auctionId))
            ));
            if (response.isSuccess()) {
                Type listType = new TypeToken<List<BidHistoryPoint>>() {}.getType();
                List<BidHistoryPoint> points = gson.fromJson(response.getData(), listType);
                return points == null ? Collections.emptyList() : points;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return Collections.emptyList();
    }

    private record BidHistoryPayload(String auctionId) {}
}