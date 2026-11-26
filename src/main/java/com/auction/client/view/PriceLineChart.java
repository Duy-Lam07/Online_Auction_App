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
    private int pointCounter = 0;

    public PriceLineChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Lượt trả giá");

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
        addPricePoint(LocalTime.now().format(timeFormatter), price);
    }

    public void addPricePoint(String customTimeLabel, double price) {
        pointCounter++;
        String uniqueLabel = "#" + pointCounter + " (" + customTimeLabel + ")";
        Platform.runLater(() -> {
            priceSeries.getData().add(new XYChart.Data<>(uniqueLabel, price));
            if (priceSeries.getData().size() > 20) {
                priceSeries.getData().remove(0);
            }
        });
    }

    public void clearData() {
        pointCounter = 0;
        Platform.runLater(() -> priceSeries.getData().clear());
    }
}