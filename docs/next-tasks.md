# Next tasks

Saved 30 December 2026. iOS first; Android testing release preparation is now documented.

## Planned
- [ ] Confirm the latest CI run passed
- [ ] Backend staging configuration (secrets, database, photo storage, proxy headers for rate limits)
- [ ] Hosting with an `https` address and a domain
- [ ] WhatsApp integration (scope to be decided, see below)
- [ ] `codemagic.yaml` for iOS TestFlight

## Start early (outside approval or verification needed)
- [ ] Apple Developer Program membership, App Store Connect app record for `za.co.kasiconnect`, API key for Codemagic
- [ ] Meta business verification, a dedicated WhatsApp number and approved message templates
- [ ] SMSPortal account (testers cannot sign in on a hosted server without SMS or WhatsApp codes)
- [ ] Lawyer review of terms and privacy notice; operator name, information officer, privacy contact

## Needed before others test
- [ ] Privacy policy at a public web address
- [ ] Host the admin portal and set the first admin
- [ ] A few real listings, published only with each business's consent
- [ ] App name and icon
- [ ] Database backups with a tested restore, and error tracking
- [ ] Production map tile provider
- [ ] Replace public Nominatim geocoding before usage grows; while piloting, keep one backend replica, enforce its rate limit/cache, and do not send private home addresses

## Android testing release
- [ ] Follow [Android testing release setup](android-testing.md): Play Console app, upload key, Codemagic signing and internal testing track
- [ ] Add tester accounts and share the Play testing opt-in link

## Before public launch
- [ ] Independent security and privacy review
- [ ] Incident response procedure
- [ ] Test on real, low-end phones

## To decide: what WhatsApp should do
The app already opens a WhatsApp chat with a business. "Integration" could also mean:
1. Sending sign-in codes by WhatsApp, with SMS as a fallback
2. Helping merchants sign up over WhatsApp (the spec lists this as later)
3. Sending notifications (belongs with Release 2 orders)
