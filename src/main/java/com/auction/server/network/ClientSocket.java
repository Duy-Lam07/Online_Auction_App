package com.auction.server.network;

import com.google.gson.Gson;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ClientSocket {
    private static ClientSocket instance;
    private volatile Socket socket;
    private volatile PrintWriter out;
    private volatile BufferedReader in;
    private final Gson gson = new Gson();
    private final List<Consumer<String>> listeners = new ArrayList<>();
    private volatile boolean isConnected = false;
    private volatile String connectedHost;
    private volatile int connectedPort = -1;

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
        Socket currentSocket = socket;
        return isConnected && currentSocket != null && currentSocket.isConnected() && !currentSocket.isClosed();
    }

    public boolean isConnectedTo(String host, int port) {
        return isConnected()
                && host != null
                && host.equalsIgnoreCase(connectedHost)
                && port == connectedPort;
    }

    public synchronized void connect(String host, int port) {
        if (isConnectedTo(host, port)) {
            return;
        }
        close();

        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            int perAttemptTimeoutMs = Math.max(1500, 5000 / Math.max(1, addresses.length));
            Socket connectedSocket = null;
            IOException lastException = null;

            for (InetAddress address : addresses) {
                Socket candidate = new Socket();
                try {
                    candidate.connect(new InetSocketAddress(address, port), perAttemptTimeoutMs);
                    connectedSocket = candidate;
                    break;
                } catch (IOException ex) {
                    lastException = ex;
                    try {
                        candidate.close();
                    } catch (IOException ignored) {
                    }
                }
            }

            if (connectedSocket == null) {
                throw (lastException != null) ? lastException : new IOException("Không thể kết nối tới " + host + ":" + port);
            }

            socket = connectedSocket;
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            connectedHost = host;
            connectedPort = port;
            isConnected = true;

            final BufferedReader readerRef = in;
            Thread listenerThread = new Thread(() -> {
                try {
                    String message;
                    while ((message = readerRef.readLine()) != null) {
                        try {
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
                        } catch (Exception ex) {
                            System.err.println("Lỗi xử lý message từ server: " + message);
                            ex.printStackTrace();
                        }
                    }
                } catch (IOException e) {
                    System.err.println("Mất kết nối tới Server: " + e.getMessage());
                } finally {
                    isConnected = false;
                    connectedHost = null;
                    connectedPort = -1;
                    ApiClient.getInstance().failAllPending("Mất kết nối tới server.");
                }
            }, "client-socket-listener");
            listenerThread.setDaemon(true);
            listenerThread.start();

        } catch (IOException e) {
            isConnected = false;
            connectedHost = null;
            connectedPort = -1;
            System.err.println("Không thể kết nối tới Server: " + e.getMessage());
        }
    }

    public synchronized boolean sendMessage(String msg) {
        if (isConnected() && out != null) {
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
        isConnected = false;
        connectedHost = null;
        connectedPort = -1;

        Socket currentSocket = socket;
        PrintWriter currentOut = out;
        BufferedReader currentIn = in;
        socket = null;
        out = null;
        in = null;

        // Đóng socket trước để giải phóng readLine() đang block trên listenerThread, tránh deadlock ở BufferedReader.close()
        if (currentSocket != null && !currentSocket.isClosed()) {
            try {
                currentSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        if (currentOut != null) {
            currentOut.close();
        }
        if (currentIn != null) {
            try {
                currentIn.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}