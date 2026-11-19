package com.auction.client.view;

import javafx.application.Platform;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class PriceLineChart {

    private final LineChart<String, Number> lineChart;
    private final XYChart.Series<String, Number> priceSeries;
    private final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");

    public PriceLineChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Thời gian");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Giá đấu (VNĐ)");
        yAxis.setForceZeroInRange(false);

        this.lineChart = new LineChart<>(xAxis, yAxis);
        this.lineChart.setTitle("Biểu đồ diễn biến giá thời gian thực");
        this.lineChart.setAnimated(false);
        this.lineChart.setLegendVisible(false);

        this.priceSeries = new XYChart.Series<>();
        this.priceSeries.setName("Giá dẫn đầu");
        this.lineChart.getData().add(priceSeries);
    }

    public LineChart<String, Number> getChart() {
        return lineChart;
    }

    public void addPricePoint(double price) {
        String timeLabel = LocalTime.now().format(timeFormatter);
        Platform.runLater(() -> {
            priceSeries.getData().add(new XYChart.Data<>(timeLabel, price));
            // Giữ tối đa 20 mốc gần nhất để biểu đồ không bị dồn chữ
            if (priceSeries.getData().size() > 20) {
                priceSeries.getData().remove(0);
            }
        });
    }

    public void clearData() {
        Platform.runLater(() -> priceSeries.getData().clear());
    }
}