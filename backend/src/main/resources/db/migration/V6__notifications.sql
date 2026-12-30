CREATE TABLE notifications (
    id                uuid PRIMARY KEY,
    user_id           uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    order_id          uuid NOT NULL REFERENCES orders ON DELETE CASCADE,
    notification_type varchar(30) NOT NULL
        CHECK (notification_type IN (
            'ORDER_SUBMITTED', 'ORDER_ACCEPTED', 'ORDER_REJECTED', 'ORDER_CANCELLED',
            'ORDER_EXPIRED', 'ORDER_READY', 'ORDER_COMPLETED'
        )),
    recipient_role    varchar(10) NOT NULL CHECK (recipient_role IN ('CUSTOMER', 'MERCHANT')),
    created_at        timestamptz NOT NULL,
    read_at           timestamptz,
    UNIQUE (order_id, user_id, notification_type)
);

CREATE INDEX notifications_user_created_idx ON notifications (user_id, created_at DESC, id);
CREATE INDEX notifications_user_unread_idx ON notifications (user_id, created_at DESC)
    WHERE read_at IS NULL;
