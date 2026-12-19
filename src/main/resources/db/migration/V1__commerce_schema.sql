CREATE TABLE users (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 name VARCHAR(255), email VARCHAR(255), password VARCHAR(255), phone_number VARCHAR(255),
 role TINYINT, created_at DATETIME(6), CONSTRAINT idx_users_email UNIQUE(email)
);
CREATE TABLE categories (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255) UNIQUE, created_at DATETIME(6)
);
CREATE TABLE products (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255), description VARCHAR(255),
 image_url LONGTEXT, price DECIMAL(38,2), stock INT NOT NULL DEFAULT 0,
 category_id BIGINT, created_at DATETIME(6),
 CHECK (stock >= 0), FOREIGN KEY (category_id) REFERENCES categories(id),
 INDEX idx_products_category_id(category_id), INDEX idx_products_name(name)
);
CREATE TABLE addresses (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, street VARCHAR(255), city VARCHAR(255), state VARCHAR(255),
 zip_code VARCHAR(255), country VARCHAR(255), user_id BIGINT, created_at DATETIME(6),
 FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE TABLE orders (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, total_price DECIMAL(38,2), created_at DATETIME(6),
 customer_id BIGINT, idempotency_key VARCHAR(80), request_hash VARCHAR(64),
 CONSTRAINT uk_checkout_retry UNIQUE(customer_id,idempotency_key)
);
CREATE TABLE order_items (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, quantity INT NOT NULL, price DECIMAL(38,2), status TINYINT,
 user_id BIGINT, product_id BIGINT, order_id BIGINT, created_at DATETIME(6),
 FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(product_id) REFERENCES products(id),
 FOREIGN KEY(order_id) REFERENCES orders(id),
 INDEX idx_order_items_user_id(user_id), INDEX idx_order_items_product_id(product_id),
 INDEX idx_order_items_order_id(order_id), INDEX idx_order_items_status(status)
);
CREATE TABLE payments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, amount DECIMAL(38,2), method VARCHAR(255), status VARCHAR(255),
 order_id BIGINT UNIQUE, created_at DATETIME(6), FOREIGN KEY(order_id) REFERENCES orders(id)
);
CREATE TABLE reviews (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, content VARCHAR(255), rating INT NOT NULL,
 product_id BIGINT, user_id BIGINT, created_at DATETIME(6),
 FOREIGN KEY(product_id) REFERENCES products(id), FOREIGN KEY(user_id) REFERENCES users(id)
);
