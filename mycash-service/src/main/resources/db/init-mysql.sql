-- MyCash — MySQL 8.0 库表初始化（与实体 com.mycash.modules.user.entity.User 对齐）
--
-- 方式一（推荐新手）：只建库后启动应用
--   spring.jpa.hibernate.ddl-auto=update 时会自动建/改表，库需存在或可连接创建。
--
-- 方式二：在本机客户端执行本脚本（示例，密码按你机器修改）
--   mysql -h 127.0.0.1 -P 3306 -u root -p < src/main/resources/db/init-mysql.sql
--
-- 若在图形工具中执行：先执行 CREATE DATABASE 与 USE，再执行 CREATE TABLE。

CREATE DATABASE IF NOT EXISTS mycash
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE mycash;

CREATE TABLE IF NOT EXISTS users (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    username       VARCHAR(64)  NOT NULL COMMENT '登录名',
    password_hash  VARCHAR(255) NOT NULL COMMENT 'BCrypt 密码',
    nickname       VARCHAR(64)  NULL COMMENT '昵称',
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    parent_id BIGINT NULL,
    name VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_system TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    source VARCHAR(32) NOT NULL COMMENT 'ALIPAY/WECHAT/MANUAL',
    transaction_no VARCHAR(128) NOT NULL,
    transaction_time DATETIME(6) NOT NULL,
    category_id BIGINT NULL,
    counterparty VARCHAR(255) NULL,
    description VARCHAR(512) NULL,
    amount DECIMAL(19, 4) NOT NULL,
    direction VARCHAR(16) NOT NULL COMMENT 'INCOME/EXPENSE/NEUTRAL',
    status VARCHAR(64) NULL,
    raw_data TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_user_transaction_no UNIQUE (user_id, transaction_no),
    KEY idx_transactions_user_time (user_id, transaction_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

INSERT IGNORE INTO categories (id, parent_id, name, sort_order, is_system) VALUES
(1, NULL, '餐饮美食', 1, 1),
(2, NULL, '交通出行', 2, 1),
(3, NULL, '购物消费', 3, 1),
(4, NULL, '居家生活', 4, 1),
(5, NULL, '充值缴费', 5, 1),
(6, NULL, '休闲娱乐', 6, 1),
(7, NULL, '医疗健康', 7, 1),
(8, NULL, '教育培训', 8, 1),
(9, NULL, '投资理财', 9, 1),
(10, NULL, '互助保障', 10, 1),
(11, NULL, '公益捐赠', 11, 1),
(12, NULL, '其他', 99, 1);
