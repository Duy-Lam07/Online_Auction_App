SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS users (
    user_id INT NOT NULL AUTO_INCREMENT,
    username VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'BIDDER',
    balance BIGINT NOT NULL DEFAULT 0,
    unavailable_balance BIGINT NOT NULL DEFAULT 0,
    request VARCHAR(20) NULL DEFAULT NULL,
    display_name VARCHAR(100) NULL,
    gender VARCHAR(10) NULL,
    full_name VARCHAR(100) NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(100) NULL,
    address VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    UNIQUE KEY uq_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS items (
    item_id INT NOT NULL AUTO_INCREMENT,
    seller_id INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT NULL,
    category VARCHAR(100) NULL,
    image_path VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (item_id),
    KEY idx_items_seller (seller_id),
    CONSTRAINT fk_items_seller
        FOREIGN KEY (seller_id) REFERENCES users (user_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auctions (
    auction_id INT NOT NULL AUTO_INCREMENT,
    item_id INT NOT NULL,
    seller_id INT NOT NULL,
    starting_price DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    step_price DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    current_highest_bid DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    leading_bidder_id INT NULL DEFAULT NULL,
    start_time DATETIME NOT NULL,
    end_time DATETIME NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    PRIMARY KEY (auction_id),
    KEY idx_auctions_item (item_id),
    KEY idx_auctions_status_time (status, start_time, end_time),
    CONSTRAINT fk_auctions_item
        FOREIGN KEY (item_id) REFERENCES items (item_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auctions_seller
        FOREIGN KEY (seller_id) REFERENCES users (user_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auctions_leading_bidder
        FOREIGN KEY (leading_bidder_id) REFERENCES users (user_id)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS bid_transactions (
    bid_id INT NOT NULL AUTO_INCREMENT,
    auction_id INT NOT NULL,
    bidder_id INT NOT NULL,
    amount DECIMAL(18, 2) NOT NULL,
    bid_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (bid_id),
    KEY idx_bid_transactions_auction_time (auction_id, bid_time),
    CONSTRAINT fk_bid_transactions_auction
        FOREIGN KEY (auction_id) REFERENCES auctions (auction_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_bid_transactions_bidder
        FOREIGN KEY (bidder_id) REFERENCES users (user_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auction_orders (
    order_id INT NOT NULL AUTO_INCREMENT,
    auction_id INT NOT NULL,
    item_id INT NOT NULL,
    seller_id INT NOT NULL,
    winner_id INT NOT NULL,
    final_price DECIMAL(18, 2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'WAITING_PAYMENT',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (order_id),
    UNIQUE KEY uq_auction_orders_auction (auction_id),
    KEY idx_auction_orders_seller (seller_id),
    KEY idx_auction_orders_winner (winner_id),
    CONSTRAINT fk_auction_orders_auction
        FOREIGN KEY (auction_id) REFERENCES auctions (auction_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auction_orders_item
        FOREIGN KEY (item_id) REFERENCES items (item_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auction_orders_seller
        FOREIGN KEY (seller_id) REFERENCES users (user_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auction_orders_winner
        FOREIGN KEY (winner_id) REFERENCES users (user_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auto_bids (
    auto_bid_id INT NOT NULL AUTO_INCREMENT,
    auction_id INT NOT NULL,
    bidder_id INT NOT NULL,
    max_bid DECIMAL(18, 2) NOT NULL,
    step_price DECIMAL(18, 2) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (auto_bid_id),
    UNIQUE KEY uq_auto_bids_auction_bidder (auction_id, bidder_id),
    CONSTRAINT fk_auto_bids_auction
        FOREIGN KEY (auction_id) REFERENCES auctions (auction_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auto_bids_bidder
        FOREIGN KEY (bidder_id) REFERENCES users (user_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auto_bid_logs (
    log_id INT NOT NULL AUTO_INCREMENT,
    auction_id INT NOT NULL,
    bidder_id INT NOT NULL,
    bid_amount DECIMAL(18, 2) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    KEY idx_auto_bid_logs_auction (auction_id),
    CONSTRAINT fk_auto_bid_logs_auction
        FOREIGN KEY (auction_id) REFERENCES auctions (auction_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_auto_bid_logs_bidder
        FOREIGN KEY (bidder_id) REFERENCES users (user_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auction_items (
    id INT NOT NULL AUTO_INCREMENT,
    item_name VARCHAR(255) NOT NULL,
    current_bid DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO users (username, password, role, balance, unavailable_balance, display_name)
VALUES ('admin', 'admin123', 'ADMIN', 0, 0, 'Administrator');