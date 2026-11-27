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
    @DisplayName("Khởi tạo HikariDataSource với đầy đủ thông số pool và timeout")
    void staticInitialization_configuresPoolProperly() throws Exception {
        Field poolField = DatabaseConnection.class.getDeclaredField("pool");
        poolField.setAccessible(true);
        HikariDataSource pool = (HikariDataSource) poolField.get(null);

        assertNotNull(pool);
        assertFalse(pool.isClosed());
        assertEquals(3, pool.getMaximumPoolSize());
        assertEquals(1, pool.getMinimumIdle());
        assertEquals(30000L, pool.getConnectionTimeout());
        assertEquals(5000L, pool.getValidationTimeout());
        assertEquals(540000L, pool.getMaxLifetime());
        assertEquals(60000L, pool.getKeepaliveTime());
        assertEquals(300000L, pool.getIdleTimeout());
        assertEquals("SELECT 1", pool.getConnectionTestQuery());
        assertEquals(-1L, pool.getInitializationFailTimeout());
    }

    @Test
    @Order(4)
    @DisplayName("Vòng đời pool: shutdown() đóng pool an toàn và chặn getConnection() sau đó")
    void postInitialization_lifecycleBehavesCleanly() throws Exception {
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