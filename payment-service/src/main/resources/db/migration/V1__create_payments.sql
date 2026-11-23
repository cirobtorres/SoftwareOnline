CREATE TABLE payments (
      id             UUID                        NOT NULL,
      order_id       VARCHAR(64)                 NOT NULL,
      preference_id  VARCHAR(100)                NOT NULL,
      mp_payment_id  BIGINT,
      status         VARCHAR(20)                 NOT NULL,
      status_detail  VARCHAR(100),
      amount         NUMERIC(12, 2)              NOT NULL,
      currency       VARCHAR(3)                  NOT NULL,
      payer_email    VARCHAR(254)                NOT NULL,
      init_point     VARCHAR(500)                NOT NULL,
      created_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
      updated_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,

      CONSTRAINT pk_payments PRIMARY KEY (id),
      CONSTRAINT uq_payments_order_id UNIQUE (order_id),
      CONSTRAINT ck_payments_status CHECK (status IN (
          'REJECTED', 'CANCELLED', 'PENDING', 'IN_PROCESS',
          'APPROVED', 'REFUNDED', 'CHARGED_BACK'
      ))
);
