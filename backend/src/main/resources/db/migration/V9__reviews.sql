ALTER TABLE orders
    ADD CONSTRAINT orders_review_ownership_key UNIQUE (id, customer_id, business_id);

CREATE TABLE reviews (
    id                uuid PRIMARY KEY,
    order_id          uuid NOT NULL UNIQUE,
    customer_id       uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    business_id       uuid NOT NULL REFERENCES businesses ON DELETE CASCADE,
    rating            smallint NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment           varchar(1000) CHECK (comment IS NULL OR length(trim(comment)) BETWEEN 1 AND 1000),
    status            varchar(10) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    moderation_reason varchar(500),
    moderated_by      uuid,
    moderated_at      timestamptz,
    created_at        timestamptz NOT NULL,
    CONSTRAINT reviews_order_ownership_fk
        FOREIGN KEY (order_id, customer_id, business_id)
        REFERENCES orders (id, customer_id, business_id) ON DELETE CASCADE,
    CONSTRAINT reviews_moderation_state_check CHECK (
        (status = 'PENDING' AND moderation_reason IS NULL AND moderated_by IS NULL AND moderated_at IS NULL)
        OR
        (status IN ('APPROVED', 'REJECTED') AND moderation_reason IS NOT NULL
            AND moderated_by IS NOT NULL AND moderated_at IS NOT NULL)
    )
);
CREATE INDEX reviews_business_public_idx ON reviews (business_id, created_at DESC)
    WHERE status = 'APPROVED';
CREATE INDEX reviews_queue_idx ON reviews (created_at, id) WHERE status = 'PENDING';
CREATE INDEX reviews_customer_idx ON reviews (customer_id, created_at DESC);

CREATE FUNCTION verify_review_order_completed() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM orders o
        WHERE o.id = NEW.order_id
          AND o.customer_id = NEW.customer_id
          AND o.business_id = NEW.business_id
          AND o.status = 'COMPLETED'
    ) THEN
        RAISE EXCEPTION 'A review requires the matching completed order'
            USING ERRCODE = 'check_violation', CONSTRAINT = 'reviews_completed_order_check';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER reviews_completed_order_check
    BEFORE INSERT OR UPDATE OF order_id, customer_id, business_id ON reviews
    FOR EACH ROW EXECUTE FUNCTION verify_review_order_completed();
