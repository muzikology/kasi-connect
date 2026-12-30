# Phase 8: Free time-limited promotions

## Scope

Allow owners of published businesses to publish free promotions. Active promotions appear on the business profile and in discovery, without sponsored ranking or payment.

## Behavior

- Owners can create, edit, and end promotions for their own published businesses.
- A business can have at most three active promotions at a time.
- Each promotion starts immediately when created and has a title, optional description, and an owner-selected end time; its duration cannot exceed 30 days.
- Promotions are visible only while their business is published and the promotion is active. Expired and ended promotions remain in the owner's management view but disappear from public discovery.
- Promotions do not change discovery ranking and are not sponsored results.

## Done when

- Flyway creates the promotion schema and constraints.
- Backend tests cover ownership, validation, active limits, time boundaries, and public visibility.
- Merchants can manage promotions; customers see active promotions on business profiles and discovery cards.
- `./mvnw verify`, `flutter analyze`, `flutter test`, and the web release build pass.
