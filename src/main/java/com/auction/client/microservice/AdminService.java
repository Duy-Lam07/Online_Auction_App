package com.auction.client.microservice;

import com.auction.common.dto.DashboardStatsDTO;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.google.gson.Gson;


public class AdminService {
    private static final Gson gson = new Gson();

    public DashboardStatsDTO getDashboardStatistics() throws Exception {
        ApiRequest request = new ApiRequest("GET_DASHBOARD_STATS", null);

        //  Gọi qua getInstance() và dùng hàm request()
        ApiResponse response = ApiClient.getInstance().request(request);

        if (response.isSuccess() && response.getData() != null) {

            String jsonData = response.getData();
            return gson.fromJson(jsonData, DashboardStatsDTO.class);
        } else {
            throw new Exception("Lỗi lấy dữ liệu thống kê từ server: " + response.getMessage());
        }
    }
}