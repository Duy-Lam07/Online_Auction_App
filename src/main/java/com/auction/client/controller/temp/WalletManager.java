// package com.auction.client.controller.temp;

// import javafx.collections.FXCollections;
// import javafx.collections.ObservableList;

// import java.io.*;
// import java.time.LocalDateTime;
// import java.util.ArrayList;
// import java.util.HashMap;
// import java.util.List;
// import java.util.Map;
// import com.auction.common.dto.Transaction;

// public class WalletManager implements Serializable {
//     private static final long serialVersionUID = 1L;
//     private static final String FILE_PATH = "wallet_data.dat";
//     private static WalletManager instance;

//     // Lưu số dư riêng cho từng tài khoản
//     private Map<String, Double> userBalances = new HashMap<>();

//     // Lưu lịch sử giao dịch RIÊNG BIỆT cho từng tài khoản: Map<Username, Danh sách giao dịch>
//     private Map<String, List<Transaction>> userTransactions = new HashMap<>();

//     private WalletManager() {
//         loadData();
//     }

//     public static synchronized WalletManager getInstance() {
//         if (instance == null) {
//             instance = new WalletManager();
//         }
//         return instance;
//     }

//     public double getBalance(String username) {
//         if (username == null || username.trim().isEmpty()) return 0.0;
//         // Mặc định 1.000.000 VNĐ cho tài khoản mới (hoặc 0 tùy ní điều chỉnh)
//         return userBalances.getOrDefault(username.trim(), 1000000.0);
//     }

//     public boolean deposit(String username, double amount) {
//         if (username == null || amount <= 0) return false;
//         String u = username.trim();
//         double current = getBalance(u);
//         userBalances.put(u, current + amount);

//         // Thêm vào danh sách giao dịch riêng của user đó
//         userTransactions.computeIfAbsent(u, k -> new ArrayList<>())
//                 .add(0, new Transaction());

//         saveData();
//         return true;
//     }

//     public boolean withdraw(String username, double amount) {
//         if (username == null || amount <= 0) return false;
//         String u = username.trim();
//         double current = getBalance(u);
//         if (current < amount) {
//             return false; // Số dư không đủ hoặc số tiền không hợp lệ
//         }

//         userBalances.put(u, current - amount);

//         // Thêm vào danh sách giao dịch riêng của user đó
//         userTransactions.computeIfAbsent(u, k -> new ArrayList<>())
//                 .add(0, new Transaction(u, "Rút tiền", amount, LocalDateTime.now()));

//         saveData();
//         return true;
//     }

//     public ObservableList<Transaction> getTransactionsByUser(String username) {
//         if (username == null || username.trim().isEmpty()) {
//             return FXCollections.observableArrayList();
//         }
//         List<Transaction> list = userTransactions.getOrDefault(username.trim(), new ArrayList<>());
//         return FXCollections.observableArrayList(list);
//     }

//     private void saveData() {
//         try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
//             oos.writeObject(userBalances);
//             oos.writeObject(userTransactions);
//         } catch (IOException e) {
//             e.printStackTrace();
//         }
//     }

//     @SuppressWarnings("unchecked")
//     private void loadData() {
//         File file = new File(FILE_PATH);
//         if (!file.exists()) return;

//         try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
//             Object objBalances = ois.readObject();
//             Object objTx = ois.readObject();

//             if (objBalances instanceof Map) {
//                 userBalances = (Map<String, Double>) objBalances;
//             }
//             if (objTx instanceof Map) {
//                 userTransactions = (Map<String, List<Transaction>>) objTx;
//             }
//         } catch (Exception e) {
//             e.printStackTrace();
//         }
//     }
// }