package com.auction.client.controller.temp;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProductManager {
    private static ProductManager instance;
    private static final String FILE_PATH = "products.dat";
    private final ObservableList<Product> productList = FXCollections.observableArrayList();

    private ProductManager() {
        loadProductsFromFile();
        if (productList.isEmpty()) {
            initDefaultProducts();
        }
    }

    public static synchronized ProductManager getInstance() {
        if (instance == null) {
            instance = new ProductManager();
        }
        return instance;
    }

    // LẤY TẤT CẢ SẢN PHẨM (SỬA LỖI getAllProducts)
    public ObservableList<Product> getAllProducts() {
        return productList;
    }

    // LẤY SẢN PHẨM ĐANG ĐẤU GIÁ
    public ObservableList<Product> getLiveProducts() {
        ObservableList<Product> live = FXCollections.observableArrayList();
        LocalDateTime now = LocalDateTime.now();
        for (Product p : productList) {
            if (p.getEndDateTime() == null || p.getEndDateTime().isAfter(now)) {
                live.add(p);
            }
        }
        return live;
    }

    // THÊM SẢN PHẨM (SỬA LỖI addProduct)
    public void addProduct(Product product) {
        if (product != null) {
            productList.add(0, product);
            saveProductsToFile();
        }
    }

    // XÓA SẢN PHẨM (SỬA LỖI removeProduct)
    public void removeProduct(Product product) {
        if (product != null) {
            productList.remove(product);
            saveProductsToFile();
        }
    }

    private void initDefaultProducts() {
        Product p1 = new Product("UET Logo Pin", 1000000, 50000, "Vật phẩm lưu niệm UET", "", LocalDateTime.now().plusHours(15));
        Product p2 = new Product("F4 Laptop", 10000000, 500000, "Laptop cấu hình cao", "", LocalDateTime.now().plusHours(20));
        productList.add(p1);
        productList.add(p2);
        saveProductsToFile();
    }

    public void saveProductsToFile() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            oos.writeObject(new ArrayList<>(productList));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    private void loadProductsFromFile() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            List<Product> loaded = (List<Product>) ois.readObject();
            productList.clear();
            productList.addAll(loaded);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}