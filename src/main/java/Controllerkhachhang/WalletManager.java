package Controllerkhachhang;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WalletManager {
    private static WalletManager instance;
    private static final String FILE_PATH = "wallet_data.dat";

    private Map<String, Double> userBalances = new HashMap<>();
    private List<Transaction> allTransactions = new ArrayList<>();

    private WalletManager() {
        loadData();
    }

    public static synchronized WalletManager getInstance() {
        if (instance == null) {
            instance = new WalletManager();
        }
        return instance;
    }

    public double getBalance(String username) {
        return userBalances.getOrDefault(username, 1000000.0); // Mặc định 1.000.000 VNĐ cho tài khoản mới
    }

    public boolean deposit(String username, double amount) {
        if (amount <= 0) return false;
        double current = getBalance(username);
        userBalances.put(username, current + amount);
        allTransactions.add(0, new Transaction(username, "Nạp tiền", amount, LocalDateTime.now()));
        saveData();
        return true;
    }

    public boolean withdraw(String username, double amount) {
        double current = getBalance(username);
        if (amount <= 0 || current < amount) {
            return false; // Số dư không đủ hoặc số tiền không hợp lệ
        }
        userBalances.put(username, current - amount);
        allTransactions.add(0, new Transaction(username, "Rút tiền", amount, LocalDateTime.now()));
        saveData();
        return true;
    }

    public ObservableList<Transaction> getTransactionsByUser(String username) {
        ObservableList<Transaction> userList = FXCollections.observableArrayList();
        for (Transaction t : allTransactions) {
            if (username != null && username.equals(t.getUsername())) {
                userList.add(t);
            }
        }
        return userList;
    }

    private void saveData() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(FILE_PATH))) {
            oos.writeObject(userBalances);
            oos.writeObject(allTransactions);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    private void loadData() {
        File file = new File(FILE_PATH);
        if (!file.exists()) return;

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            userBalances = (Map<String, Double>) ois.readObject();
            allTransactions = (List<Transaction>) ois.readObject();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}