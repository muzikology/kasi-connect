# MVP decisions

Choices made where the specification was silent. Change them as the product needs.

## Sign-in
| Setting | Value |
|---|---|
| OTP | 6 digits, 5 minutes, 5 guesses, stored as a keyed hash |
| Requests | 60 s between codes; per hour: 5 per number, 10 per device, 20 per IP address |
| Access token | 15 minutes |
| Refresh token | 30 days, rotated on each use; reuse ends that sign-in everywhere |
| Admin second factor | Authenticator app (TOTP), set up at first admin sign-in |
| Extra tables | `otp_challenges`, `refresh_tokens`, `admin_mfa` |

The first person to sign in with an admin's number can set up the authenticator, so do that as soon as `ADMIN_PHONE` is set. To reset a lost authenticator, delete the user's row in `admin_mfa`.

## Listings
- A product or service is required to submit, so the catalogue was built together with registration.
- Changes to name, category or new photos on a live listing are held for review; the listing stays live with the old details. Other edits apply immediately.
- Agents (granted by an admin) create drafts against the owner's number. Only the owner can submit, after verifying that number. Unclaimed drafts are deleted after 30 days.
- "Phone verified" means the contact number is the owner's sign-in number. "Identity verified" is set by an admin.
- Hours whose closing time is not after the opening time run into the next day.
- Owners are asked in the app to confirm details every 30 days.

## Community recommendations
- The listing entry point offers the existing owner/manager registration flow or a separate short community recommendation form. Recommendations are stored separately and never grant the recommender business-management access.
- Recommendation contact details are private and accepted only with the recommender's explicit permission to share and contact. Contact numbers are cleared after rejection or owner claim; recommendation photos are metadata-stripped, private to administrators, and removed after rejection or owner claim.
- Administrators review recommendations. Potential matches against existing listings and recommendations are flagged for review; a recommender must confirm visible published matches before submitting.
- An administrator may invite an owner only when contact permission and a phone number are present. The single-use invitation code is stored as a keyed hash, expires after seven days, and is bound to the invited phone. The signed-in owner must verify that phone with OTP and explicitly enter the code to claim.
- Claiming creates a normal owner-controlled draft prefilled with the suggested name, category, area and verified owner phone. The owner completes the existing registration requirements and submits it through the existing moderation process; publication and identity verification remain separate.
- Submitters can view recommendation status. Recommendation records are included in account export and are deleted with the submitter's account; unused invitation records are purged after expiry.

## Location privacy
- Home-based listings show a point snapped to a grid of about 500 m. Street address and landmark are never public for them.
- Public distances are measured from the public point.
- An area without a pin uses the area's approximate centre (`backend/src/main/resources/areas.json`).

## Retention
Sign-in codes about 1 day; expired sessions 30 days; report network identifiers 30 days; accounts and listings until deleted. Audit entries are kept, without names or numbers.

## Not yet decided
- Legal text is a draft (`backend/src/main/resources/legal/`). Change the version in `ConsentService` when the text changes.
- Production map tiles: pass `--dart-define=MAP_TILE_URL=...`. The public OpenStreetMap server is for light use only.
