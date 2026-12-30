# Phase 8: Complete admin portal

## Scope

Connect the existing administrator workflows and add a read-only audit log view. The current backend already provides MFA-protected listing, report, agent, review, and audit endpoints.

## Behavior

- Admins sign in with OTP and pass the existing authenticator-based second factor.
- The portal exposes listing moderation, report resolution, review moderation, signup-agent management, and audit-log viewing.
- The audit view uses the existing paginated `/admin/audit` endpoint and displays action, actor ID, target type/ID, reason, and timestamp.
- Audit entries are read-only; the portal does not provide editing or deletion.
- Keep authorization, decision recording, and audit writes in the backend. Do not add a new schema or dependency.

## Done when

- The portal has an Audit tab with loading, empty, retryable error, and paginated states.
- API and UI tests cover audit response rendering and page navigation.
- `npm test` and `npm run build` pass in `admin/`.
