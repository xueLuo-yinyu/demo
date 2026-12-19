CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(200) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL
);

CREATE TABLE IF NOT EXISTS user_sessions (
    token VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    expires_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    INDEX idx_session_user (user_id)
);

CREATE TABLE IF NOT EXISTS dishes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    category VARCHAR(30) NOT NULL,
    protein VARCHAR(100),
    spice_level VARCHAR(20) NOT NULL,
    image_url VARCHAR(300),
    on_shelf TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    INDEX idx_dish_category (category),
    INDEX idx_dish_on_shelf (on_shelf)
);

CREATE TABLE IF NOT EXISTS dish_allergens (
    dish_id BIGINT NOT NULL,
    allergen VARCHAR(20) NOT NULL,
    PRIMARY KEY (dish_id, allergen)
);

CREATE TABLE IF NOT EXISTS dish_option_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dish_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    required TINYINT(1) NOT NULL DEFAULT 0,
    sort_order INT NOT NULL DEFAULT 0,
    INDEX idx_group_dish (dish_id)
);

CREATE TABLE IF NOT EXISTS dish_options (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    price_delta DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    sort_order INT NOT NULL DEFAULT 0,
    INDEX idx_option_group (group_id)
);

CREATE TABLE IF NOT EXISTS dish_daily_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_date DATE NOT NULL,
    dish_id BIGINT NOT NULL,
    total_stock INT NOT NULL,
    remaining_stock INT NOT NULL,
    UNIQUE KEY uk_menu_date_dish (menu_date, dish_id),
    INDEX idx_menu_date (menu_date)
);

CREATE TABLE IF NOT EXISTS user_preferences (
    user_id BIGINT PRIMARY KEY,
    allergens VARCHAR(300) NOT NULL DEFAULT '',
    preferred_cuisines VARCHAR(300) NOT NULL DEFAULT '',
    spice_preference VARCHAR(20),
    flavor_preference VARCHAR(20),
    budget_min DECIMAL(10,2),
    budget_max DECIMAL(10,2),
    recommend_enabled TINYINT(1) NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS user_addresses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    address VARCHAR(200) NOT NULL,
    created_at DATETIME NOT NULL,
    INDEX idx_address_user (user_id)
);

CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(40) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    delivery_date DATE NOT NULL,
    meal_period VARCHAR(20) NOT NULL,
    address VARCHAR(200) NOT NULL,
    status VARCHAR(20) NOT NULL,
    total_amount DECIMAL(10,2) NOT NULL,
    idempotency_key VARCHAR(64) NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    UNIQUE KEY uk_order_user_idem (user_id, idempotency_key),
    INDEX idx_order_user_date (user_id, delivery_date),
    INDEX idx_order_status (status)
);

CREATE TABLE IF NOT EXISTS order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    dish_id BIGINT NOT NULL,
    dish_name VARCHAR(100) NOT NULL,
    image_url VARCHAR(300),
    unit_price DECIMAL(10,2) NOT NULL,
    options_json VARCHAR(1000),
    options_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    quantity INT NOT NULL,
    subtotal DECIMAL(10,2) NOT NULL,
    INDEX idx_item_order (order_id)
);
