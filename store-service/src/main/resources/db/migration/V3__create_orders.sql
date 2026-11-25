CREATE TABLE orders (
    id              UUID                        NOT NULL,
    public_token    UUID                        NOT NULL,
    cart_id         UUID,
    payer_email     VARCHAR(254)                NOT NULL,
    status          VARCHAR(20)                 NOT NULL,
    payment_status  VARCHAR(20),
    total           NUMERIC(12, 2)              NOT NULL,
    paid_at         TIMESTAMP(6) WITH TIME ZONE,
    created_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_orders PRIMARY KEY (id),
    CONSTRAINT uq_orders_public_token UNIQUE (public_token),
    -- Um carrinho gera no máximo um pedido
    CONSTRAINT uq_orders_cart_id UNIQUE (cart_id),
    CONSTRAINT fk_orders_cart FOREIGN KEY (cart_id) REFERENCES carts (id),
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'REFUNDED')),
    CONSTRAINT ck_orders_total CHECK (total > 0)
);

CREATE TABLE order_items (
    id          UUID           NOT NULL,
    order_id    UUID           NOT NULL,
    product_id  UUID           NOT NULL,
    title       VARCHAR(256)   NOT NULL,
    unit_price  NUMERIC(12, 2) NOT NULL,
    quantity    INTEGER        NOT NULL,

    CONSTRAINT pk_order_items PRIMARY KEY (id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT uq_order_items_order_product UNIQUE (order_id, product_id),
    CONSTRAINT ck_order_items_quantity CHECK (quantity > 0)
);

CREATE INDEX ix_orders_created_at ON orders (created_at DESC);
CREATE INDEX ix_orders_status_created_at ON orders (status, created_at DESC);
