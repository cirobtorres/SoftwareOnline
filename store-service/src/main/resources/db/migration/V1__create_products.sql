CREATE TABLE products (
    id           UUID                        NOT NULL,
    slug         VARCHAR(100)                NOT NULL,
    name         VARCHAR(256)                NOT NULL,
    description  VARCHAR(2000),
    price        NUMERIC(12, 2)              NOT NULL,
    image_url    VARCHAR(500),
    active       BOOLEAN                     NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    deleted_at   TIMESTAMP(6) WITH TIME ZONE,

    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT ck_products_price CHECK (price > 0)
);

CREATE UNIQUE INDEX uq_products_slug_not_deleted ON products (slug) WHERE deleted_at IS NULL;
CREATE INDEX ix_products_not_deleted_name ON products (name) WHERE deleted_at IS NULL;
