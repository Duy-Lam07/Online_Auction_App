package com.auction.client.microservice;

import com.auction.common.dto.Transaction;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

public class TransactionService {
    private final ApiClient apiClient = ApiClient.getInstance();
    private final Gson gson = new Gson();

    public List<Transaction> getAllTransactions() {
        try {
            ApiResponse response = apiClient.request(new ApiRequest("GET_ALL_TRANSACTIONS", ""));
            if (response.isSuccess()) {
                Type listType = new TypeToken<List<Transaction>>() {}.getType();
                return gson.fromJson(response.getData(), listType);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return Collections.emptyList();
    }
}