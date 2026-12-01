-- Phase 4: license keys become SECRETS (SPEC §8.4).
-- The old table kept the key in plain text (key_value) and SQL cannot encrypt it with the
-- application key (AES-256-GCM). There is no production database yet (FASES), so the old
-- table is dropped: development keys are imported again through the admin panel (/admin/chaves).
DROP TABLE license_keys;

CREATE TABLE license_keys (
    id               UUID                        NOT NULL,
    product_id       UUID                        NOT NULL,
    -- AES-256-GCM of the key (ciphertext + 16-byte tag), AAD = id. Decrypted only by the
    -- notification-service, when it builds the e-mail
    key_ciphertext   BYTEA                       NOT NULL,
    -- 12 random bytes, unique per key (a repeated nonce breaks GCM)
    key_nonce        BYTEA                       NOT NULL,
    -- HMAC-SHA256 (own secret) of the key: finds duplicates without decrypting
    key_fingerprint  VARCHAR(64)                 NOT NULL,
    -- Last 4 characters, for the masked listing (the full key never goes back to the browser)
    key_last4        VARCHAR(4)                  NOT NULL,
    status           VARCHAR(20)                 NOT NULL,
    -- One key per purchased UNIT: (order_item_id, unit_index) is unique, unit_index = 1..quantity
    order_item_id    UUID,
    unit_index       SMALLINT,
    created_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    created_by       UUID,
    reserved_at      TIMESTAMP(6) WITH TIME ZONE,
    delivered_at     TIMESTAMP(6) WITH TIME ZONE,
    revoked_at       TIMESTAMP(6) WITH TIME ZONE,

    CONSTRAINT pk_license_keys PRIMARY KEY (id),
    CONSTRAINT fk_license_keys_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_license_keys_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id),
    CONSTRAINT fk_license_keys_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT uq_license_keys_product_fingerprint UNIQUE (product_id, key_fingerprint),
    -- Idempotency: a retried webhook / redelivered message can never give a unit a second key
    CONSTRAINT uq_license_keys_order_item_unit UNIQUE (order_item_id, unit_index),
    CONSTRAINT uq_license_keys_nonce UNIQUE (key_nonce),
    CONSTRAINT ck_license_keys_nonce_size CHECK (octet_length(key_nonce) = 12),
    CONSTRAINT ck_license_keys_status CHECK (status IN ('AVAILABLE', 'RESERVED', 'DELIVERED', 'REVOKED')),
    -- Allocated keys (and only them) point to a unit of an order item
    CONSTRAINT ck_license_keys_allocation CHECK (
        (status IN ('RESERVED', 'DELIVERED')) = (order_item_id IS NOT NULL AND unit_index IS NOT NULL AND reserved_at IS NOT NULL)
    ),
    CONSTRAINT ck_license_keys_unit_index CHECK (unit_index IS NULL OR unit_index >= 1),
    CONSTRAINT ck_license_keys_delivered CHECK ((status = 'DELIVERED') = (delivered_at IS NOT NULL)),
    CONSTRAINT ck_license_keys_revoked CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL))
);

-- Allocation: oldest AVAILABLE key of the product (FOR UPDATE SKIP LOCKED)
CREATE INDEX ix_license_keys_available ON license_keys (product_id, created_at) WHERE status = 'AVAILABLE';
-- Admin listing per product and the stock counters
CREATE INDEX ix_license_keys_product_status ON license_keys (product_id, status);

-- Paid but no key in stock: waits for an import (SPEC §8.4)
ALTER TABLE orders DROP CONSTRAINT ck_orders_status;
ALTER TABLE orders ADD CONSTRAINT ck_orders_status CHECK (status IN ('PENDING_PAYMENT', 'AWAITING_STOCK', 'PAID', 'REFUNDED'));
-- Orders waiting for stock are served in payment order
CREATE INDEX ix_orders_awaiting_stock ON orders (paid_at) WHERE status = 'AWAITING_STOCK';
