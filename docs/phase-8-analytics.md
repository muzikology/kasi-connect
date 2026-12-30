# Phase 8: Merchant analytics

## Scope

Give each business owner a private, aggregate view of activity for their own business. Analytics use data already collected by KasiConnect; they do not add impression tracking or infer revenue from order requests.

## Behavior

- Owners can request analytics only for a business they own.
- The dashboard offers rolling 7-day, 30-day, and 90-day windows.
- Order requests and enquiries created in the selected window are counted by their current status.
- Current saved-favourite total and all-time approved-review average/count are shown separately from the selected-window metrics.
- The API returns aggregates only. It does not expose customer names, phone numbers, order contents, enquiry messages, or reviewer identities.
- Orders are requests, not proof of completed payment; analytics must not label them as sales or revenue.
- No profile-view tracking, new analytics event table, new dependencies, or database migration is in scope.

## Done when

- A read-only owner-scoped endpoint returns the described aggregates and validates the selected period.
- The merchant app displays the analytics for a managed business with an explicit period selector and loading, empty, and error states.
- Backend tests cover ownership, period boundaries, status aggregation, and privacy-safe response fields.
- Flutter tests cover period selection and displaying the aggregate results.
- `./mvnw verify`, `flutter analyze`, `flutter test`, and the web release build pass.
