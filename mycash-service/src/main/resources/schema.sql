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

CREATE TABLE IF NOT EXISTS categories (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NULL,
    name VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_system BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    source VARCHAR(32) NOT NULL,
    transaction_no VARCHAR(128) NOT NULL,
    order_no VARCHAR(128),
    related_order_no VARCHAR(128),
    transaction_time DATETIME(6) NOT NULL,
    accounting_time DATETIME(6) NOT NULL,
    category_id BIGINT,
    counterparty VARCHAR(255),
    description VARCHAR(512),
    amount DECIMAL(19, 4) NOT NULL,
    direction VARCHAR(16) NOT NULL,
    flow_type VARCHAR(32) NOT NULL DEFAULT 'PAYMENT',
    status VARCHAR(64),
    raw_data TEXT,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_user_transaction_no UNIQUE (user_id, transaction_no)
);

UPDATE transactions
SET accounting_time = transaction_time
WHERE accounting_time IS NULL;

UPDATE transactions
SET order_no = transaction_no
WHERE order_no IS NULL OR order_no = '';

UPDATE transactions
SET flow_type = CASE WHEN direction = 'NEUTRAL' THEN 'NEUTRAL' ELSE 'PAYMENT' END
WHERE flow_type IS NULL OR flow_type = '';

INSERT IGNORE INTO categories (id, parent_id, name, sort_order, is_system) VALUES
(1, NULL, '餐饮美食', 1, TRUE),
(2, NULL, '交通出行', 2, TRUE),
(3, NULL, '购物消费', 3, TRUE),
(4, NULL, '居家生活', 4, TRUE),
(5, NULL, '充值缴费', 5, TRUE),
(6, NULL, '休闲娱乐', 6, TRUE),
(7, NULL, '医疗健康', 7, TRUE),
(8, NULL, '教育培训', 8, TRUE),
(9, NULL, '投资理财', 9, TRUE),
(10, NULL, '互助保障', 10, TRUE),
(11, NULL, '公益捐赠', 11, TRUE),
(12, NULL, '其他', 99, TRUE);

UPDATE transactions
SET direction = 'NEUTRAL',
    flow_type = 'NEUTRAL'
WHERE direction <> 'NEUTRAL'
  AND (
      raw_data LIKE '%不计收支%'
      OR status LIKE '%关闭%'
      OR status LIKE '%失败%'
      OR status LIKE '%撤销%'
      OR status LIKE '%取消%'
      OR status LIKE '%作废%'
      OR status LIKE '%超时%'
  );

UPDATE transactions
SET flow_type = 'REFUND',
    direction = 'INCOME'
WHERE flow_type <> 'REFUND'
  AND (
      status LIKE '%退款%'
      OR description LIKE '%退款%'
      OR raw_data LIKE '%退款%'
      OR raw_data LIKE '%退回%'
  );
