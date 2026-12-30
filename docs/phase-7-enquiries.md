# Phase 7: Business enquiries

## Scope

Let signed-in customers send a short enquiry to a published business. Businesses follow up directly by phone or WhatsApp; KasiConnect does not provide in-app chat or push delivery.

## Behavior

- Customers submit a message from a published business profile. The form explains that the customer's account phone number is shared with the business for follow-up.
- Customers can review their own submitted enquiries.
- The owning business can list and view its enquiries, including the customer contact number, and mark an enquiry handled.
- Users can only access enquiries for themselves or a business they own.
- A new enquiry creates an in-app notification for the owning business.
- Enquiry and notification records are removed with the associated account; deleting a business removes its saved association.
- The account data export includes the customer's enquiry messages and status.

## Done when

- Flyway creates the enquiry schema and extends notifications for enquiry references.
- Backend integration tests cover submission, ownership, contact visibility, status changes, notification delivery, and export.
- Mobile customers can submit and view enquiries; merchants can review and mark them handled.
- Privacy and consent copy explains phone-number sharing for enquiries.
- `./mvnw verify`, `flutter analyze`, and `flutter test` pass.
