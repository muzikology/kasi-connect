CREATE TABLE enquiries (
    id           uuid PRIMARY KEY,
    customer_id  uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    business_id  uuid REFERENCES businesses ON DELETE SET NULL,
    business_name varchar(100) NOT NULL,
    message      varchar(2000) NOT NULL CHECK (length(trim(message)) BETWEEN 1 AND 2000),
    status       varchar(10) NOT NULL CHECK (status IN ('OPEN', 'HANDLED')),
    created_at   timestamptz NOT NULL,
    handled_at   timestamptz
);
CREATE INDEX enquiries_customer_idx ON enquiries (customer_id, created_at DESC);
CREATE INDEX enquiries_business_idx ON enquiries (business_id, created_at DESC);

ALTER TABLE notifications ALTER COLUMN order_id DROP NOT NULL;
ALTER TABLE notifications
    ADD COLUMN enquiry_id uuid REFERENCES enquiries ON DELETE CASCADE;
ALTER TABLE notifications
    DROP CONSTRAINT notifications_notification_type_check;
ALTER TABLE notifications
    ADD CONSTRAINT notifications_notification_type_check
        CHECK (notification_type IN (
            'ORDER_SUBMITTED', 'ORDER_ACCEPTED', 'ORDER_REJECTED', 'ORDER_CANCELLED',
            'ORDER_EXPIRED', 'ORDER_READY', 'ORDER_COMPLETED', 'ENQUIRY_SUBMITTED'
        ));
ALTER TABLE notifications
    ADD CONSTRAINT notifications_one_resource_check
        CHECK ((order_id IS NULL) <> (enquiry_id IS NULL));
ALTER TABLE notifications
    ADD CONSTRAINT notifications_enquiry_event_unique
        UNIQUE (enquiry_id, user_id, notification_type);
