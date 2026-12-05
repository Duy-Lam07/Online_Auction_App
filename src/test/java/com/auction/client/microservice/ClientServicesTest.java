package com.auction.client.microservice;

import com.auction.client.session.UserSession;
import com.auction.common.model.users.Admin;
import com.auction.common.model.users.Bidder;
import com.auction.common.model.users.Seller;
import com.auction.common.model.users.User;
import com.auction.server.network.ApiClient;
import com.auction.server.network.ApiRequest;
import com.auction.server.network.ApiResponse;
import com.auction.server.network.ClientSocket;
import com.google.gson.Gson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class ClientServicesTest {

    private final Gson gson = new Gson();
    private final List<ApiRequest> sentRequests = new ArrayList<>();
    private Function<ApiRequest, ApiResponse> responseHandler;
    private UserSession userSession;
    private AuthService authService;
    private UserService userService;

    @BeforeEach
    void setUp() throws Exception {
        ClientSocket.resetInstance();
        sentRequests.clear();
        userSession = UserSession.getInstance();
        userSession.cleanUserSession();

        ClientSocket clientSocket = ClientSocket.getInstance();
        Socket connectedFakeSocket = new Socket() {
            @Override
            public boolean isConnected() {
                return true;
            }

            @Override
            public boolean isClosed() {
                return false;
            }
        };

        PrintWriter interceptingWriter = new PrintWriter(new StringWriter()) {
            @Override
            public void println(String line) {
                if (line != null && line.startsWith("API:")) {
                    ApiRequest req = gson.fromJson(line.substring("API:".length()), ApiRequest.class);
                    sentRequests.add(req);
                    if (responseHandler != null) {
                        ApiResponse raw = responseHandler.apply(req);
                        if (raw != null) {
                            ApiResponse resp = new ApiResponse(req.getRequestId(), raw.isSuccess(), raw.getMessage(), raw.getData());
                            ApiClient.getInstance().complete(resp);
                        }
                    }
                }
            }
        };

        setField(clientSocket, "socket", connectedFakeSocket);
        setField(clientSocket, "out", interceptingWriter);
        setField(clientSocket, "isConnected", true);

        authService = new AuthService(ApiClient.getInstance(), userSession);
        userService = new UserService(ApiClient.getInstance(), userSession);
    }

    @AfterEach
    void tearDown() {
        userSession.cleanUserSession();
        ClientSocket.resetInstance();
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    @DisplayName("AuthService.login kiểm tra dữ liệu đầu vào và lưu đúng role vào UserSession")
    void login_validatesInputAndSetsSession() throws Exception {
        assertThrows(ValidationException.class, () -> authService.login("", "123"));
        assertThrows(ValidationException.class, () -> authService.login("dat", " "));

        responseHandler = req -> new ApiResponse(
                req.getRequestId(),
                true,
                "OK",
                "{\"id\":\"5\",\"username\":\"seller1\",\"role\":\"SELLER\",\"balance\":200000,\"unavailableBalance\":50000}"
        );

        User loggedIn = authService.login("seller1", "secret");
        assertInstanceOf(Seller.class, loggedIn);
        assertEquals("5", loggedIn.getId());
        assertEquals(200_000L, loggedIn.getBalance());
        assertEquals(50_000L, loggedIn.getUnvailableBalance());
        assertSame(loggedIn, userSession.getCurrentUser());

        responseHandler = req -> new ApiResponse(req.getRequestId(), false, "sai tài khoản hoặc mật khẩu", null);
        assertThrows(ServiceOperationException.class, () -> authService.login("x", "y"));
    }

    @Test
    @DisplayName("AuthService.registerBidder kiểm tra mật khẩu mạnh và xử lý trùng username")
    void registerBidder_validatesPasswordAndHandlesDuplicate() throws Exception {
        assertThrows(ValidationException.class, () -> authService.registerBidder("u", "weak", "weak"));
        assertThrows(ValidationException.class, () -> authService.registerBidder("u", "Strong@123", "Other@123"));

        responseHandler = req -> new ApiResponse(req.getRequestId(), false, "DUPLICATE_USERNAME", null);
        assertThrows(DuplicateUsernameException.class,
                () -> authService.registerBidder("dat", "Strong@123", "Strong@123"));

        responseHandler = req -> new ApiResponse(req.getRequestId(), true, "OK", null);
        assertDoesNotThrow(() -> authService.registerBidder("newuser", "Strong@123", "Strong@123"));
    }

    @Test
    @DisplayName("AuthService.logoutCurrentUser xóa phiên ngay cả khi chưa kết nối server")
    void logout_clearsSessionEvenWhenDisconnected() {
        userSession.setCurrentUser(new Admin("1", "admin", "p", 0));
        ClientSocket.resetInstance();

        assertDoesNotThrow(() -> authService.logoutCurrentUser());
        assertFalse(userSession.isLoggedIn());
    }

    @Test
    @DisplayName("UserService cập nhật ví và kiểm tra nạp tiền hợp lệ")
    void userService_refreshesWalletAndValidatesDeposit() {
        userSession.setCurrentUser(new Bidder("7", "bidder7", "p", 100_000L, 0L));

        responseHandler = req -> {
            if ("GET_WALLET".equals(req.getAction())) {
                return new ApiResponse(req.getRequestId(), true, "OK",
                        "{\"availableBalance\":350000,\"unavailableBalance\":120000}");
            }
            return new ApiResponse(req.getRequestId(), true, "OK", null);
        };

        UserService.WalletBalance wallet = userService.refreshCurrentUserWallet();
        assertEquals(350_000L, wallet.availableBalance());
        assertEquals(120_000L, wallet.unavailableBalance());
        assertEquals(350_000L, userSession.getCurrentUser().getBalance());

        assertFalse(userService.deposit(0));
        assertFalse(userService.deposit(-5000));
        assertTrue(userService.deposit(50_000L));
        assertEquals(2, sentRequests.size());
    }
}
