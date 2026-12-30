# Phase 7: In-app order notifications

## Scope

Add a persistent in-app inbox for order events. Notify the owning merchant about new requests and notify the other participant when an order changes state. This includes telling customers when unanswered requests expire.

This slice does not add push delivery, enquiries, favourites, or Release 3 features.

## Behavior

- Notifications belong to one user and contain only the information needed to identify the event and open its order.
- A new order notifies the owning merchant.
- Merchant status changes notify the customer; customer cancellations notify the merchant.
- System expiry notifies the customer.
- Notification creation is atomic with the corresponding order change and is idempotent for each order event and recipient.
- Authenticated users can list their notifications, see unread state, and mark their own notifications as read. They cannot read or update another user's notifications.
- Account deletion removes associated notifications.
- The account data export includes the user's notification metadata.

## Done when

- Flyway creates the notification schema and required indexes/constraints.
- Backend integration tests cover order-event delivery, expiry, idempotency, read state, and user isolation.
- Mobile users can open an inbox, view notifications, and navigate to the referenced order.
- `./mvnw verify`, `flutter analyze`, and `flutter test` pass.
