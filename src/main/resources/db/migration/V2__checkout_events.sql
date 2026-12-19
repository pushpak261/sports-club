ALTER TABLE order_items ADD COLUMN stock_reserved BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE order_outbox (
 id VARCHAR(36) PRIMARY KEY, type VARCHAR(40) NOT NULL, order_id BIGINT NOT NULL, item_id BIGINT,
 created_at DATETIME(6) NOT NULL, published_at DATETIME(6),
 INDEX idx_outbox_pending(published_at,created_at)
);
CREATE TABLE processed_order_events (
 id VARCHAR(36) PRIMARY KEY, type VARCHAR(40) NOT NULL, order_id BIGINT NOT NULL, item_id BIGINT
);
