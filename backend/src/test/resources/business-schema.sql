CREATE TABLE IF NOT EXISTS users (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(50) NOT NULL UNIQUE,
 display_name VARCHAR(80) NOT NULL, phone VARCHAR(32) UNIQUE,
 password_hash VARCHAR(255), enabled BOOLEAN DEFAULT TRUE NOT NULL
);
CREATE TABLE IF NOT EXISTS roles (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) NOT NULL UNIQUE);
CREATE TABLE IF NOT EXISTS user_roles (user_id BIGINT NOT NULL, role_id BIGINT NOT NULL, PRIMARY KEY(user_id, role_id));
CREATE TABLE IF NOT EXISTS member_accounts (user_id BIGINT PRIMARY KEY, points BIGINT NOT NULL DEFAULT 0, version INT DEFAULT 0 NOT NULL);

CREATE TABLE IF NOT EXISTS categories (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(64) NOT NULL, sort_order INT DEFAULT 0 NOT NULL
);
CREATE TABLE IF NOT EXISTS products (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, category_id BIGINT NOT NULL, name VARCHAR(80) NOT NULL,
 english_name VARCHAR(120), description VARCHAR(255), tone VARCHAR(24), tea_color VARCHAR(16), badge VARCHAR(40),
 status VARCHAR(16) DEFAULT 'ON_SALE' NOT NULL, sort_order INT DEFAULT 0 NOT NULL
);
CREATE TABLE IF NOT EXISTS product_variants (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT NOT NULL, name VARCHAR(48) NOT NULL,
 price_cents BIGINT NOT NULL, available BOOLEAN DEFAULT TRUE NOT NULL
);
CREATE TABLE IF NOT EXISTS product_options (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT NOT NULL, group_name VARCHAR(32) NOT NULL,
 name VARCHAR(48) NOT NULL, price_cents BIGINT DEFAULT 0 NOT NULL
);
CREATE TABLE IF NOT EXISTS stores (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(120) NOT NULL, address VARCHAR(255) NOT NULL,
 latitude DECIMAL(9,6) NOT NULL, longitude DECIMAL(9,6) NOT NULL,
 open_time VARCHAR(8) NOT NULL, close_time VARCHAR(8) NOT NULL,
 status VARCHAR(24) DEFAULT 'OPEN' NOT NULL, sort_order INT DEFAULT 0 NOT NULL
);

CREATE TABLE IF NOT EXISTS coupon_templates (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(80) NOT NULL, points_cost BIGINT NOT NULL,
 discount_cents BIGINT NOT NULL, minimum_cents BIGINT NOT NULL, valid_days INT NOT NULL,
 per_user_limit INT NOT NULL, remaining_stock INT NOT NULL, enabled BOOLEAN DEFAULT TRUE NOT NULL,
 starts_at TIMESTAMP NULL, ends_at TIMESTAMP NULL
);
CREATE TABLE IF NOT EXISTS user_coupons (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, template_id BIGINT NOT NULL,
 name_snapshot VARCHAR(120) NOT NULL, discount_cents BIGINT NOT NULL, minimum_cents BIGINT NOT NULL,
 status VARCHAR(16) NOT NULL, locked_order_id BIGINT NULL, expires_at TIMESTAMP NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS coupon_user_quotas (
 user_id BIGINT NOT NULL, template_id BIGINT NOT NULL, redeemed_count INT NOT NULL,
 PRIMARY KEY(user_id, template_id)
);
CREATE TABLE IF NOT EXISTS coupon_redemptions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, request_id VARCHAR(64) NOT NULL,
 template_id BIGINT NOT NULL, coupon_id BIGINT NOT NULL, ledger_id BIGINT NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL, UNIQUE(user_id, request_id)
);

CREATE TABLE IF NOT EXISTS orders (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(40) NOT NULL UNIQUE,
 request_id VARCHAR(64) NOT NULL, user_id BIGINT NOT NULL, status VARCHAR(24) NOT NULL,
 total_cents BIGINT NOT NULL, discount_cents BIGINT NOT NULL, paid_cents BIGINT NOT NULL,
 earned_points BIGINT DEFAULT 0 NOT NULL, coupon_id BIGINT NULL, pickup_code VARCHAR(24) NOT NULL,
 pickup_date DATE NOT NULL, expires_at TIMESTAMP NOT NULL, paid_at TIMESTAMP NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL, version INT DEFAULT 0 NOT NULL,
 UNIQUE(user_id, request_id)
);
CREATE TABLE IF NOT EXISTS order_items (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
 variant_id BIGINT NOT NULL, name_snapshot VARCHAR(80) NOT NULL, spec_snapshot VARCHAR(500) NOT NULL,
 unit_price_cents BIGINT NOT NULL, quantity INT NOT NULL
);
CREATE TABLE IF NOT EXISTS payment_records (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, merchant_payment_no VARCHAR(64) NOT NULL,
 channel VARCHAR(24) NOT NULL, channel_transaction_id VARCHAR(64) NOT NULL, amount_cents BIGINT NOT NULL,
 currency CHAR(3) NOT NULL, status VARCHAR(16) NOT NULL, confirmed_at TIMESTAMP NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
 UNIQUE(merchant_payment_no), UNIQUE(channel, channel_transaction_id)
);
CREATE TABLE IF NOT EXISTS points_ledger (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, amount BIGINT NOT NULL,
 balance_after BIGINT NOT NULL, business_type VARCHAR(24) NOT NULL, business_id VARCHAR(64) NOT NULL,
 idempotency_key VARCHAR(96) NOT NULL UNIQUE, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);

MERGE INTO roles KEY(id) VALUES (1, 'CUSTOMER'), (2, 'STAFF'), (3, 'ADMIN');
INSERT INTO users(id, username, display_name, enabled) VALUES (1, 'member_1', '测试会员', TRUE);
INSERT INTO member_accounts(user_id, points) VALUES (1, 250);
INSERT INTO categories(id, name, sort_order) VALUES (1, '原叶鲜奶茶', 1), (2, '清爽鲜果茶', 2), (3, '轻盈纯茶', 3);
INSERT INTO products(id, category_id, name, description, status, sort_order) VALUES
 (1, 1, '茉莉白月光', '横县茉莉 · 清甜鲜奶', 'ON_SALE', 1),
 (2, 2, '蜜桃乌龙', '白桃果肉 · 高山乌龙', 'ON_SALE', 2);
INSERT INTO product_variants(id, product_id, name, price_cents) VALUES
 (11, 1, '标准杯', 1800), (12, 1, '加大杯', 2100), (21, 2, '标准杯', 2200), (22, 2, '加大杯', 2500);
INSERT INTO product_options(id, product_id, group_name, name, price_cents) VALUES
 (101, 1, '温度', '正常冰', 0), (102, 1, '温度', '少冰', 0), (103, 1, '温度', '去冰', 0), (104, 1, '温度', '热饮', 0),
 (105, 1, '甜度', '标准糖', 0), (106, 1, '甜度', '五分糖', 0), (107, 1, '甜度', '三分糖', 0), (108, 1, '甜度', '不另加糖', 0),
 (109, 1, '加料', '不加料', 0), (110, 1, '加料', '珍珠', 200),
 (201, 2, '温度', '正常冰', 0), (202, 2, '温度', '热饮', 0),
 (203, 2, '甜度', '五分糖', 0), (204, 2, '加料', '珍珠', 200);
INSERT INTO coupon_templates(id, name, points_cost, discount_cents, minimum_cents, valid_days, per_user_limit, remaining_stock)
 VALUES (1, '满 20 减 5', 100, 500, 2000, 30, 2, 100);
INSERT INTO stores(id, name, address, latitude, longitude, open_time, close_time, status, sort_order) VALUES
 (1, '茶序 · 城市花园店', '上海市黄浦区西藏中路 268 号', 31.230416, 121.473701, '10:00', '22:00', 'OPEN', 1),
 (2, '茶序 · 静安寺店', '上海市静安区南京西路 1618 号', 31.223188, 121.445369, '09:30', '22:00', 'OPEN', 2),
 (3, '茶序 · 徐家汇店', '上海市徐汇区虹桥路 1 号', 31.195100, 121.436400, '10:00', '23:00', 'OPEN', 3),
 (4, '茶序 · 陆家嘴店', '上海市浦东新区世纪大道 8 号', 31.239700, 121.499800, '10:00', '22:30', 'OPEN', 4),
 (5, '茶序 · 中山公园店', '上海市长宁区长宁路 1018 号', 31.222600, 121.418000, '10:00', '21:30', 'OPEN', 5);
