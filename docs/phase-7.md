# Phase 7: Release 2 order requests

## Scope

Implement authenticated customer order requests and merchant order handling on published listings. This slice does not process payments, store delivery addresses, or add enquiries, favourites, promotions, or notification delivery.

## Behavior

- A customer submits one request for one published business, with one or more available, priced catalogue items and quantities.
- The business must be open and offer the selected delivery or collection method when the request is submitted.
- The API accepts a client-generated order ID so retrying the same request is idempotent.
- Order lines preserve item name, quantity, unit price, and ZAR currency as submitted-time snapshots.
- Delivery addresses are not collected or stored; customers coordinate delivery details directly with the business.
- Payment remains cash or direct to the business; KasiConnect does not take payment.
- New orders begin as `SUBMITTED` and expire after a configurable interval, initially 15 minutes.
- Customers and the owning merchant can view an order. Only the customer or owning merchant may perform an allowed transition.
- Record each status transition, including system expiry. Rejected, cancelled, and expired requests remain visible in order history.

## State transitions

- Customer: `SUBMITTED -> CANCELLED`.
- Merchant: `SUBMITTED -> ACCEPTED | REJECTED`.
- Merchant: `ACCEPTED -> READY | CANCELLED`.
- Customer or merchant: `ACCEPTED -> CANCELLED` with a reason.
- Merchant: `READY -> COMPLETED | CANCELLED`.
- System: `SUBMITTED -> EXPIRED`.

## Done when

- Flyway creates the order, line snapshot, and status-history schema.
- API integration tests cover authentication, ownership, business-open and fulfilment validation, idempotency, snapshots, status transitions, cancellation reasons, and expiry.
- Mobile customers can submit and view orders; merchants can view and update orders.
- `./mvnw verify`, `flutter analyze`, and `flutter test` pass.
