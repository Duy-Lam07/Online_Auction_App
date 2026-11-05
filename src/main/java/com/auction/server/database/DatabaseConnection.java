package com.auction.server.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;

public class DatabaseConnection {
    private static final HikariDataSource pool;

    static {
        String dbUrl = System.getenv("DB_URL");
        String dbUser = System.getenv("DB_USER");
        String dbPassword = System.getenv("DB_PASSWORD");

        if (dbUrl == null || dbUser == null || dbPassword == null) {
            throw new RuntimeException("Missing required database environment variables: DB_URL, DB_USER, or DB_PASSWORD");
        }

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Không tìm thấy MySQL Driver", e);
        }

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(dbUrl);
        cfg.setUsername(dbUser);
        cfg.setPassword(dbPassword);

        cfg.setMaximumPoolSize(2);
        
        cfg.setMinimumIdle(1);

        cfg.setConnectionTimeout(30000);
        cfg.setValidationTimeout(5000);

        cfg.setMaxLifetime(540000);        
        cfg.setKeepaliveTime(60000);
        cfg.setIdleTimeout(300000);

        cfg.setInitializationFailTimeout(-1);
        
        cfg.addDataSourceProperty("connectTimeout", "30000");
        cfg.addDataSourceProperty("socketTimeout", "60000");
        
        pool = new HikariDataSource(cfg);
    }

    private DatabaseConnection() {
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