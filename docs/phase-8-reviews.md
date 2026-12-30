# Phase 8: Order-verified business reviews

## Scope

Let customers review businesses after a completed KasiConnect order. Reviews include a 1–5 star rating and an optional comment of up to 1,000 characters. Comments are moderated and require administrator approval before becoming public.

## Behavior

- Only the customer on a completed order may submit one review for that order.
- A review is pending until an administrator approves or rejects it with a recorded reason.
- Customers can see their review's pending, approved or rejected status and the moderation reason when it is rejected.
- Public business profiles show only approved reviews and their average rating and review count. Reviewer names and contact details are not public.
- Businesses cannot edit or hide reviews.
- Admins with verified MFA can inspect the pending queue and approve or reject reviews with a required reason. Decisions are recorded in the administrator audit log.
- No merchant replies, promotions, or analytics are included in this slice.

## Done when

- Flyway creates the review schema with a unique order constraint, rating and comment constraints, and order/customer/business ownership constraints; the service allows submission only for completed orders.
- Backend tests cover eligibility, ownership, duplicate submission, moderation, audit records, and public visibility.
- The admin API and React portal support review moderation.
- Mobile customers can submit and view review status; business profiles show approved reviews and the rating aggregate.
- `./mvnw verify`, admin tests/build, `flutter analyze`, and `flutter test` pass.
