# KasiConnect specification

## 1. Vision
Customers find local businesses by name, category, product, service, food type, neighbourhood, distance, opening status and delivery or collection options. Businesses register, list what they sell and get contacted. The platform launches in Gauteng and later expands nationally.

Business model: free listings first. Premium subscriptions, featured advertising, online payments and delivery coordination come later.

## 2. Release scope

**MVP**
- Phone and OTP authentication; customer, owner and admin roles (one user can be both customer and owner)
- Business registration, profiles, categories, locations, hours and photos
- Catalogue of products and services with prices and availability
- Search, filters, nearby results and map
- WhatsApp, call and directions
- Basic admin approval, rejection and suspension
- A way to report a listing

**Release 2:** platform order requests, enquiries, notifications, favourites
**Release 3:** reviews, promotions, merchant analytics, full admin portal
**Later:** subscriptions, sponsored results, payments, delivery integration

Browsing never requires registration. Do not create tables or endpoints for later releases until they are started, but do not design in ways that block them.

## 3. Privacy and POPIA
Obtain legal advice before launch; these are engineering requirements, not a compliance guarantee.
- Plain-language privacy notice and terms, with versioned consent records
- Separate opt-in for marketing messages
- Collect only what is needed, and state the purpose
- Let users access, correct and request deletion of their data
- Define retention periods for accounts, logs, OTP records and verification documents
- Home-based businesses choose an approximate public location. Exact coordinates and addresses are never returned by public APIs, and distances must not allow them to be worked out (calculate public distance from the approximate point).
- Ask for location permission only when needed; offer manual area selection
- Strip location metadata from uploaded photos
- Encrypt in transit and at rest, restrict admin access and audit it
- Keep an incident response procedure and a named information officer
- Check where providers store data and what cross-border rules apply

## 4. Local conditions
- Low data use: compressed thumbnails, pagination, caching, lazy-loaded maps
- Support older, low-storage Android phones. Set and document the minimum OS version.
- Offline tolerance: show cached listings, keep merchant drafts, retry safely
- Informal addresses: map pin plus landmark description; street address optional
- English first, with all strings externalised for isiZulu, Sesotho and other languages
- Plain wording, large touch targets, accessible contrast
- CIPC registration is not required to list

## 5. Merchant onboarding
- Self-signup in a few short steps, savable as a draft
- Minimum to submit: name, category, contact number, area or pin, one product or service
- Agent-assisted signup: the agent creates the draft, and the owner verifies their phone and consents before submission. Record which agent helped.
- WhatsApp-assisted signup is a later option
- Seed the pilot with a few chosen Gauteng neighbourhoods. Only publish businesses that have agreed.
- Prompt owners periodically to confirm hours and prices are current

## 6. Listings and moderation
States: Draft → Pending review → Published or Rejected. Published ↔ Suspended. Rejected listings can be edited and resubmitted. Every admin action records who, when and why.

Define which edits to a published listing need re-review (name, category, photos).

Phone verification and business identity verification are separate statuses with separate labels.

## 7. Order rules (Release 2)
Statuses: Submitted, Accepted, Rejected, Cancelled, Expired, Ready, Completed.

| From | To | Who |
|---|---|---|
| Submitted | Accepted or Rejected | Merchant |
| Submitted | Cancelled | Customer |
| Submitted | Expired | System |
| Accepted | Ready | Merchant |
| Accepted | Cancelled | Either, with reason |
| Ready | Completed or Cancelled | Merchant |

- Expire unanswered orders after a configurable time (initial default: 15 minutes) and tell the customer
- No submissions to closed businesses in the first version
- Order items snapshot name, unit price, quantity and currency
- Submission is idempotent; status changes are safe under concurrency
- Record every status change
- Payment is cash or direct to the business
- Do not collect or store delivery addresses in the first order-request slice; customers coordinate delivery details directly with the business

## 8. Technical design
**Data:** UUIDs where appropriate, audit timestamps, ownership, decimal money with explicit currency (ZAR), indexes and constraints.

MVP tables: users, user_roles, consents, businesses, business_locations, categories (parent and child), business_categories, catalogue_items, business_hours, business_photos, business_verifications, listing_reports, audit_logs.

Later: enquiries, orders, order_items, notifications, favourites, reviews, promotions, subscriptions, payments.

**Authentication:** hashed OTPs with expiry, attempt limits and rate limits per number, device and IP; rotating, revocable refresh tokens; SMS provider abstraction; multi-factor authentication for admins.

**Search:** PostgreSQL full-text and trigram search, PostGIS distance and radius (longitude, latitude order). A product keyword must find businesses that sell it. Open-now uses Africa/Johannesburg time and handles overnight hours. Sponsored results, when added, are labelled and kept separate.

**Integrations:** SMS, maps, S3-compatible storage; later Firebase Cloud Messaging, WhatsApp Business, payments.

**Apps:** Flutter for Android and iOS with Home, Explore, Map and Profile, plus merchant registration and management. Add Orders in Release 2. Include loading, empty and error states and form validation.

**Design:** forest green, warm white, amber accents, strong photography, rounded clean cards, prominent search. Avoid a generic directory look.

**Operations:** Docker, GitHub Actions (build, test, static analysis, staging, approved production deploy), managed hosting, separate environments, secrets management, backups with tested restores, structured logs, health checks, error tracking.

**Testing:** unit, service, repository and API integration tests with Testcontainers, security tests, Flutter widget and key journey tests.

## 9. Phases
1. Foundation
2. Authentication and consent
3. Business management, photos and basic admin approval
4. Catalogue and hours
5. Search and map
6. MVP hardening, security and privacy review, pilot
7. Release 2
8. Release 3
9. Later monetisation
