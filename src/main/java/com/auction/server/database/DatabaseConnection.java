package com.auction.server.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DatabaseConnection {
    private static final HikariDataSource pool;

    private static final String URL = "jdbc:mysql://bhiy2yzknqwlhzebrzu3-mysql.services.clever-cloud.com:3306/bhiy2yzknqwlhzebrzu3?serverTimezone=Asia/Ho_Chi_Minh&sessionVariables=time_zone='%2B07:00'&useSSL=false&allowPublicKeyRetrieval=true";
    private static final String USER = "ud0etl7i9wgqp8yn";
    private static final String PASSWORD = "T9zk55v3NtpB4KBV2pMp";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("MySQL Driver not found", e);
        }
    }

    private DatabaseConnection() {
    }

    static {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(URL);
        cfg.setUsername(USER);
        cfg.setPassword(PASSWORD);

        cfg.setMaximumPoolSize(3);
        cfg.setMinimumIdle(1);

        cfg.setConnectionTimeout(30000);
        cfg.setValidationTimeout(5000);

        cfg.setMaxLifetime(540000);
        cfg.setKeepaliveTime(60000);
        cfg.setIdleTimeout(300000);

        cfg.setConnectionTestQuery("SELECT 1");

        cfg.setInitializationFailTimeout(-1);

        cfg.addDataSourceProperty("connectTimeout", "30000");
        cfg.addDataSourceProperty("socketTimeout", "60000");

        cfg.addDataSourceProperty("failOverReadOnly", "false");

        pool = new HikariDataSource(cfg);
    }

    public static Connection getConnection() throws SQLException {
        return pool.getConnection();
    }

    public static void shutdown() {
        if (pool != null && !pool.isClosed()) {
            pool.close();
        }
    }
}