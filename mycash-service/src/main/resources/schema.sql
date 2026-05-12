-- 启动时由 spring.sql.init 执行；与 MyBatis / 手写 init-mysql 的 users 表结构一致
CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nickname VARCHAR(64),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    source VARCHAR(32) NOT NULL,
    transaction_no VARCHAR(128) NOT NULL,
    transaction_time DATETIME(6) NOT NULL,
    category_id BIGINT,
    counterparty VARCHAR(255),
    description VARCHAR(512),
    amount DECIMAL(19, 4) NOT NULL,
    direction VARCHAR(16) NOT NULL,
    status VARCHAR(64),
    raw_data TEXT,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_user_transaction_no UNIQUE (user_id, transaction_no)
);
