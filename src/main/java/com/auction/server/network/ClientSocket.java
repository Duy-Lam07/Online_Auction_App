package com.auction.server.network;

import com.google.gson.Gson;

import java.io.*;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ClientSocket {
    private static ClientSocket instance;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private final Gson gson = new Gson();
    private final List<Consumer<String>> listeners = new ArrayList<>();
    private boolean isConnected = true;

    private ClientSocket() {}

    public static synchronized ClientSocket getInstance() {
        if (instance == null) {
            instance = new ClientSocket();
        }
        return instance;
    }

    public static synchronized void resetInstance() {
        if (instance != null) {
            instance.close();
            instance = null;
        }
    }

    public boolean isConnected() {
        return isConnected;
    }

    public void connect(String host, int port) {
        try {
            socket = new Socket(host, port);
            isConnected = true;
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            Thread listenerThread = new Thread(() -> {
                try {
                    String message;
                    while ((message = in.readLine()) != null) {
                        if (message.startsWith("API_RESPONSE:")) {
                            String json = message.substring("API_RESPONSE:".length());
                            ApiResponse response = gson.fromJson(json, ApiResponse.class);
                            ApiClient.getInstance().complete(response);
                            continue;
                        }

                        List<Consumer<String>> snapshot;
                        synchronized (listeners) {
                            snapshot = new ArrayList<>(listeners);
                        }
                        for (Consumer<String> listener : snapshot) {
                            String finalMessage = message;
                            javafx.application.Platform.runLater(() -> listener.accept(finalMessage));
                        }
                    }
                } catch (IOException e) {
                    isConnected = false;
                    System.err.println("Mất kết nối tới Server: " + e.getMessage());
                } finally {
                    isConnected = false;
                }
            });
            listenerThread.setDaemon(true);
            listenerThread.start();

        } catch (IOException e) {
            isConnected = false;
            System.err.println("Không thể kết nối tới Server: " + e.getMessage());
        }
    }

    public synchronized boolean sendMessage(String msg) {
        if (isConnected && out != null && socket != null && !socket.isClosed()) {
            out.println(msg);

            if (out.checkError()) {
                isConnected = false;
                System.out.println("Mất kết nối tới server khi gửi: " + msg);
                return false;
            }
            return true;
        } else {
            System.out.println("Chưa kết nối tới server!");
            return false;
        }
    }

    public void addMessageListener(Consumer<String> listener) {
        synchronized (listeners) {
            listeners.add(listener);
        }
    }

    public void removeMessageListener(Consumer<String> listener) {
        synchronized (listeners) {
            listeners.remove(listener);
        }
    }

    public void close() {
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            isConnected = false;
        }
    }
}