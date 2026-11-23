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

    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT uq_products_slug UNIQUE (slug),
    CONSTRAINT ck_products_price CHECK (price > 0)
);
