-- Stock of license keys. A key is "available" while order_item_id IS NULL.
CREATE TABLE license_keys (
    id             UUID                        NOT NULL,
    product_id     UUID                        NOT NULL,
    key_value      VARCHAR(500)                NOT NULL,
    order_item_id  UUID,
    assigned_at    TIMESTAMP(6) WITH TIME ZONE,
    created_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_license_keys PRIMARY KEY (id),
    CONSTRAINT fk_license_keys_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_license_keys_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id),
    CONSTRAINT uq_license_keys_product_key UNIQUE (product_id, key_value),
    -- assigned_at and order_item_id are always set (or cleared) together
    CONSTRAINT ck_license_keys_assignment CHECK ((order_item_id IS NULL) = (assigned_at IS NULL))
);

-- Fast lookup of the next available keys of a product
CREATE INDEX ix_license_keys_available ON license_keys (product_id, created_at) WHERE order_item_id IS NULL;
CREATE INDEX ix_license_keys_order_item ON license_keys (order_item_id);
