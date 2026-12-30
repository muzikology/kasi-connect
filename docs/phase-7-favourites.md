# Phase 7: Favourites

## Scope

Let signed-in users save published businesses for later. Guests can browse; saving or opening the favourites list prompts sign-in.

This slice does not add enquiries, push notifications, or Release 3 features.

## Behavior

- A user can save and remove a published business. Saving the same business twice and removing an absent favourite are safe to retry.
- Users can list their saved businesses and check whether one business is saved. The list includes only currently published businesses and public discovery fields.
- A user can access or modify only their own favourites.
- Deleting a business or user removes associated favourites.
- The account data export includes saved business IDs and save timestamps.

## Done when

- Flyway creates the favourites relation and constraints.
- Backend integration tests cover save/remove, idempotency, published-listing visibility, authentication, user isolation, and export.
- Mobile users can save or remove a business from its profile and browse/remove favourites from their profile.
- `./mvnw verify`, `flutter analyze`, and `flutter test` pass.
