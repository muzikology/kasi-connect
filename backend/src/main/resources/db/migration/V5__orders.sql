CREATE TABLE orders (
    id             uuid PRIMARY KEY,
    customer_id    uuid        REFERENCES users ON DELETE CASCADE,
    business_id    uuid        REFERENCES businesses ON DELETE SET NULL,
    business_name  varchar(100) NOT NULL,
    request_hash   varchar(64) NOT NULL,
    status         varchar(20) NOT NULL
        CHECK (status IN ('SUBMITTED', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'EXPIRED', 'READY', 'COMPLETED')),
    fulfillment    varchar(20) NOT NULL CHECK (fulfillment IN ('DELIVERY', 'COLLECTION')),
    expires_at     timestamptz NOT NULL,
    created_at     timestamptz NOT NULL,
    updated_at     timestamptz NOT NULL,
    version        bigint      NOT NULL DEFAULT 0
);
CREATE INDEX orders_customer_idx ON orders (customer_id, created_at DESC);
CREATE INDEX orders_business_idx ON orders (business_id, created_at DESC);
CREATE INDEX orders_expiry_idx ON orders (expires_at) WHERE status = 'SUBMITTED';

CREATE TABLE order_items (
    id             uuid PRIMARY KEY,
    order_id       uuid         NOT NULL REFERENCES orders ON DELETE CASCADE,
    source_item_id uuid         NOT NULL,
    item_name      varchar(100) NOT NULL,
    quantity       integer      NOT NULL CHECK (quantity BETWEEN 1 AND 99),
    unit_price     numeric(12, 2) NOT NULL CHECK (unit_price >= 0),
    currency       varchar(3)   NOT NULL CHECK (currency = 'ZAR')
);
CREATE INDEX order_items_order_idx ON order_items (order_id);

CREATE TABLE order_status_history (
    id          uuid PRIMARY KEY,
    order_id    uuid        NOT NULL REFERENCES orders ON DELETE CASCADE,
    from_status varchar(20),
    to_status   varchar(20) NOT NULL,
    actor_type  varchar(20) NOT NULL CHECK (actor_type IN ('CUSTOMER', 'MERCHANT', 'SYSTEM')),
    actor_id    uuid,
    reason      varchar(500),
    created_at  timestamptz NOT NULL
);
CREATE INDEX order_status_history_order_idx ON order_status_history (order_id, created_at);
