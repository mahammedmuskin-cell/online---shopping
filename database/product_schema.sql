-- ============================================================================
-- Product Service Database Schema & Sample Data
-- Database: product_db
-- ============================================================================

CREATE DATABASE IF NOT EXISTS product_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE product_db;

CREATE TABLE IF NOT EXISTS products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000) NULL,
    category VARCHAR(100) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    quantity INT NOT NULL,
    image_url VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT uq_products_name UNIQUE (name),
    CONSTRAINT chk_products_price_non_negative CHECK (price >= 0),
    CONSTRAINT chk_products_quantity_non_negative CHECK (quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_products_category ON products (category);
CREATE INDEX idx_products_name ON products (name);

-- Sample seed data for demonstration (INSERT IGNORE preserves any existing records)
INSERT IGNORE INTO products (name, description, category, price, quantity, image_url)
VALUES
    ('Wireless Bluetooth Headphones', 'Over-ear noise-cancelling wireless headphones with 30-hour battery life.', 'Electronics', 2499.00, 40, 'https://example.com/images/headphones.jpg'),
    ('Mechanical Gaming Keyboard', 'Compact TKL RGB mechanical keyboard with tactile brown switches.', 'Electronics', 3299.00, 25, 'https://example.com/images/keyboard.jpg'),
    ('Cotton Casual T-Shirt', '100% combed cotton crew neck t-shirt for everyday wear.', 'Clothing', 599.00, 100, 'https://example.com/images/tshirt.jpg'),
    ('Running Sneakers', 'Lightweight breathable mesh running shoes with cushioned sole.', 'Footwear', 1999.00, 35, 'https://example.com/images/sneakers.jpg'),
    ('Java Microservices Handbook', 'Comprehensive guide to building distributed systems with Spring Boot and Spring Cloud.', 'Books', 899.00, 50, 'https://example.com/images/java-book.jpg'),
    ('Stainless Steel Water Bottle', '1-litre insulated flask that keeps beverages cold for 24 hours.', 'Home & Kitchen', 749.00, 60, 'https://example.com/images/bottle.jpg');
