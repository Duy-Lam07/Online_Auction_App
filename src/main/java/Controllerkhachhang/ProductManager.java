package Controllerkhachhang;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

public class ProductManager {
    private static ProductManager instance;
    private final ObservableList<Product> productList = FXCollections.observableArrayList();
    private static final String FILE_PATH = "products.dat"; // Tệp lưu dữ liệu trên ổ cứng

    private ProductManager() {
        loadProductsFromFile(); // Tự động load dữ liệu cũ khi khởi tạo
    }

    public static synchronized ProductManager getInstance() {
        if (instance == null) {
            instance = new ProductManager();
        }
        return instance;
    }

    public ObservableList<Product> getProductList() {
        return productList;
    }

    public FilteredList<Product> getLiveProducts() {
        return new FilteredList<>(productList, p -> "Đang diễn ra".equals(p.getStatus()));
    }

    // --- LƯU DỮ LIỆU XUỐNG FILE ---
    public void saveProductsToFile() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            List<Product> listToSave = new ArrayList<>(productList);
            oos.writeObject(listToSave);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // --- ĐỌC DỮ LIỆU TỪ FILE ---
    @SuppressWarnings("unchecked")
    private void loadProductsFromFile() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            List<Product> loadedList = (List<Product>) ois.readObject();
            productList.setAll(loadedList);
        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
        }
    }
}