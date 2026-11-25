// package com.auction.server;

// import java.io.BufferedReader;
// import java.io.InputStreamReader;
// import java.net.ServerSocket;
// import java.net.Socket;
// import java.util.concurrent.ExecutorService;
// import java.util.concurrent.LinkedBlockingQueue;
// import java.util.concurrent.ThreadFactory;
// import java.util.concurrent.ThreadPoolExecutor;
// import java.util.concurrent.TimeUnit;
// import java.util.concurrent.atomic.AtomicInteger;
// import java.util.concurrent.atomic.AtomicReference;
// import java.util.regex.Matcher;
// import com.auction.server.dao.UserDAO;
// import com.auction.server.dao.AuctionDAO;
// import com.auction.server.service.AuctionService;
// import com.auction.server.engine.AuctionSession;
// import com.auction.server.dao.AuctionItemDAO;
// import com.auction.server.dao.AuctionItemDAOImpl;
// import com.auction.server.dao.AuctionDAOImpl;
// import com.auction.server.dao.TransactionDAO;
// import com.auction.server.engine.AutoBidManager;
// import com.auction.server.dao.TransactionDAOImpl;
// import com.auction.server.engine.ClientHandler;

// public class ServerApp
// {
// private static final int PORT = 12345;
//     private static final String API_PREFIX = "API:";

//     private static final ExecutorService CLIENT_EXECUTOR = new ThreadPoolExecutor(
//             50,
//             200,
//             60L,
//             TimeUnit.SECONDS,
//             new LinkedBlockingQueue<>(500),
//             namedThreadFactory("client-worker-"),
//             new ThreadPoolExecutor.AbortPolicy()
//     );

//     private static final AuctionItemDAO AUCTION_ITEM_DAO = new AuctionItemDAOImpl();
//     private static final UserDAO USER_DAO = new UserDAO();
//     private static final AuctionDAO AUCTION_DAO = new AuctionDAOImpl();
//     private static final TransactionDAO TRANSACTION_DAO = new TransactionDAOImpl();
//     private static final AuctionService AUCTION_SERVICE = AuctionService.getInstance();
//     private static final AutoBidManager AUTO_BID_MANAGER = AutoBidManager.getInstance();

//     private static final AuctionSessionRegistry SESSION_REGISTRY = new AuctionSessionRegistry(
//             AUCTION_DAO,
//             AUCTION_ITEM_DAO
//     );
//     private static final ServerNotifier NOTIFIER = new ServerNotifier(USER_DAO);
//     private static final ApiRequestDispatcher API_DISPATCHER = new ApiRequestDispatcher(
//             USER_DAO,
//             AUCTION_DAO,
//             TRANSACTION_DAO,
//             AUCTION_SERVICE,
//             NOTIFIER
//     );
//     private static final AuctionCommandHandler AUCTION_COMMAND_HANDLER = new AuctionCommandHandler(
//             USER_DAO,
//             AUCTION_DAO,
//             AUCTION_ITEM_DAO,
//             AUCTION_SERVICE,
//             AUTO_BID_MANAGER,
//             SESSION_REGISTRY,
//             NOTIFIER
//     );
//     private static final BackgroundSyncService BACKGROUND_SYNC_SERVICE = new BackgroundSyncService(
//             USER_DAO,
//             AUCTION_DAO,
//             AUTO_BID_MANAGER,
//             SESSION_REGISTRY,
//             NOTIFIER
//     );

//     public static void main(String[] args) {
//         Runtime.getRuntime().addShutdownHook(new Thread(() -> {
//             System.out.println(" đang đóng kết nối database...");
//             DatabaseConnection.shutdown();
//         }));

//         BACKGROUND_SYNC_SERVICE.start();

//         try (ServerSocket serverSocket = new ServerSocket(PORT, 200)) {
//             System.out.println("Server đang chạy trên cổng " + PORT + "...");

//             while (true) {
//                 Socket socket = serverSocket.accept();
//                 System.out.println(" Client mới kết nối: " + socket.getInetAddress().getHostAddress());

//                 ClientHandler handler = new ClientHandler(socket, -1);
//                 CLIENT_EXECUTOR.submit(() -> handleClient(socket, handler));
//             }
//         } catch (Exception e) {
//             e.printStackTrace();
//         }
//     }

//     private static void handleClient(Socket socket, ClientHandler handler) {
//         AtomicReference<com.auction.server.engine.AuctionSession> joinedSessionRef =
//                 new AtomicReference<>();

//         try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
//             String message;

//             while ((message = in.readLine()) != null) {

//                 String logMessage = message;
//                 if (message.contains("LOGIN") || message.contains("REGISTER")) {
//                     logMessage = maskSensitiveData(message);
//                 }
//                 System.out.println("Nhận: " + logMessage);

//                 if (message.startsWith(API_PREFIX)) {
//                     API_DISPATCHER.handle(message.substring(API_PREFIX.length()), handler);
//                     continue;
//                 }

//                 AUCTION_COMMAND_HANDLER.handle(message, handler, joinedSessionRef);
//             }
//         } catch (Exception e) {
//             System.out.println("Client đã ngắt kết nối.");
//         } finally {
//             AUCTION_COMMAND_HANDLER.leave(handler, joinedSessionRef);
//             NOTIFIER.unregisterClientHandler(handler.getUserId());
//             closeSocket(socket);
//             handler.close();
//         }
//     }

//     private static String maskSensitiveData(String message) {
//         if (message == null) return "";

//         //  JSON thường ─ "password":"value"(dùng khi gọi API không qua data wrapper)
//         String masked = message.replaceAll(
//                 "(?i)\"password\"\\s*:\\s*\"[^\"]*\"",
//                 "\"password\":\"***\""
//         );

//         // JSON bị escape bên trong data string ─ \"password\":\"value\"
//         masked = masked.replaceAll(
//                 "(?i)\\\\\"password\\\\\"\\s*:\\s*\\\\\".*?\\\\\"",
//                 Matcher.quoteReplacement("\\\"password\\\":\\\"***\\\"")
//         );

//         return masked;
//     }

//     private static void closeSocket(Socket socket) {
//         try {
//             socket.close();
//         } catch (Exception ignored) {
//         }
//     }

//     private static ThreadFactory namedThreadFactory(String prefix) {
//         AtomicInteger counter = new AtomicInteger(0);
//         return runnable -> {
//             Thread thread = new Thread(runnable, prefix + counter.getAndIncrement());
//             thread.setDaemon(true);
//             return thread;
//         };
//     }
// }