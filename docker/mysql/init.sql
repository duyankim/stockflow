CREATE TABLE IF NOT EXISTS products (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    price      BIGINT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS stocks (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    quantity   INT NOT NULL DEFAULT 0,
    version    BIGINT NOT NULL DEFAULT 0,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_stock_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT chk_quantity CHECK (quantity >= 0)
);

CREATE TABLE IF NOT EXISTS orders (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    idempotency_key  VARCHAR(64) NOT NULL,
    product_id       BIGINT NOT NULL,
    quantity         INT NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    created_at       DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_order_product FOREIGN KEY (product_id) REFERENCES products(id)
);
