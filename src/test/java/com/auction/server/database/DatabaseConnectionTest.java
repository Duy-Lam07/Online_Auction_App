package com.auction.server.database;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DatabaseConnection – Configuration & Lifecycle Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseConnectionTest {

    private static boolean hasRequiredEnvVars() {
        return System.getenv("DB_URL") != null
                && System.getenv("DB_USER") != null
                && System.getenv("DB_PASSWORD") != null;
    }

    @Test
    @Order(1)
    @DisplayName("Cấu trúc lớp tiện ích: constructor private, pool static final, đủ hàm getConnection & shutdown")
    void classStructure_followsUtilitySingletonPattern() throws Exception {
        Constructor<DatabaseConnection> constructor = DatabaseConnection.class.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()), "Constructor phải là private");
        assertEquals(0, DatabaseConnection.class.getConstructors().length, "Không được có constructor public");

        Field poolField = DatabaseConnection.class.getDeclaredField("pool");
        int poolModifiers = poolField.getModifiers();
        assertTrue(Modifier.isPrivate(poolModifiers));
        assertTrue(Modifier.isStatic(poolModifiers));
        assertTrue(Modifier.isFinal(poolModifiers));
        assertEquals(HikariDataSource.class, poolField.getType());

        Method getConnectionMethod = DatabaseConnection.class.getDeclaredMethod("getConnection");
        assertTrue(Modifier.isPublic(getConnectionMethod.getModifiers()));
        assertTrue(Modifier.isStatic(getConnectionMethod.getModifiers()));

        Method shutdownMethod = DatabaseConnection.class.getDeclaredMethod("shutdown");
        assertTrue(Modifier.isPublic(shutdownMethod.getModifiers()));
        assertTrue(Modifier.isStatic(shutdownMethod.getModifiers()));
    }

    @Test
    @Order(2)
    @DisplayName("MySQL JDBC Driver (com.mysql.cj.jdbc.Driver) sẵn sàng trong classpath")
    void mysqlDriver_isPresentInClasspath() {
        assertDoesNotThrow(() -> Class.forName("com.mysql.cj.jdbc.Driver"),
                "Thiếu dependency mysql-connector-j trong pom.xml");
    }

    @Test
    @Order(3)
    @DisplayName("Khởi tạo static pool theo biến môi trường DB_URL, DB_USER, DB_PASSWORD")
    void staticInitialization_handlesEnvironmentVariablesCorrectly() throws Exception {
        if (!hasRequiredEnvVars()) {
            ExceptionInInitializerError initError = assertThrows(
                    ExceptionInInitializerError.class,
                    DatabaseConnection::getConnection
            );

            Throwable cause = initError.getCause();
            assertNotNull(cause);
            assertInstanceOf(RuntimeException.class, cause);
            assertEquals(
                    "Missing required database environment variables: DB_URL, DB_USER, or DB_PASSWORD",
                    cause.getMessage()
            );
        } else {
            Field poolField = DatabaseConnection.class.getDeclaredField("pool");
            poolField.setAccessible(true);
            HikariDataSource pool = (HikariDataSource) poolField.get(null);

            assertNotNull(pool);
            assertFalse(pool.isClosed());
            assertEquals(2, pool.getMaximumPoolSize());
            assertEquals(1, pool.getMinimumIdle());
            assertEquals(30000L, pool.getConnectionTimeout());
            assertEquals(5000L, pool.getValidationTimeout());
            assertEquals(540000L, pool.getMaxLifetime());
            assertEquals(60000L, pool.getKeepaliveTime());
            assertEquals(300000L, pool.getIdleTimeout());
        }
    }

    @Test
    @Order(4)
    @DisplayName("Vòng đời sau khởi tạo: chặn dùng lại khi lỗi env hoặc đóng pool an toàn với shutdown()")
    void postInitialization_lifecycleBehavesCleanly() throws Exception {
        if (!hasRequiredEnvVars()) {
            assertThrows(NoClassDefFoundError.class, DatabaseConnection::shutdown,
                    "JVM phải từ chối truy cập class sau khi khối static khởi tạo thất bại");
        } else {
            Field poolField = DatabaseConnection.class.getDeclaredField("pool");
            poolField.setAccessible(true);
            HikariDataSource pool = (HikariDataSource) poolField.get(null);

            DatabaseConnection.shutdown();
            assertTrue(pool.isClosed(), "Pool phải chuyển sang trạng thái đã đóng sau shutdown()");

            assertDoesNotThrow(DatabaseConnection::shutdown,
                    "Gọi shutdown() lần thứ 2 khi pool đã đóng không được ném ngoại lệ");

            assertThrows(SQLException.class, DatabaseConnection::getConnection,
                    "Gọi getConnection() sau khi shutdown() phải ném SQLException");
        }
    }
}