# WASLAYN Admin — Native Android APK

Owner-only administration app. No WebView, no browser, no admin website.

- Auth: password + server-verified TOTP (MFA) against `waslayn-api`.
- Screens: dashboard, KYC queue, deposits, withdrawals, users, products,
  channels, fees, support, audit log.
- `API_BASE_URL` comes from the `API_BASE_URL` GitHub secret in CI
  (`-PapiBaseUrl=...`) or the `API_BASE_URL` environment variable for local
  builds. Missing/malformed/non-HTTPS values fail safely (backend
  unavailable) instead of crashing.
- Build: `./gradlew assembleDebug` — or GitHub Actions **Build Admin APK**.
- Requires the backend deployed via `npm run deploy:full` (D1 `waslayn-db`,
  migrations `0001`–`0005` applied) and the owner enrolled once through
  `POST /admin/auth/owner-enroll` with the `OWNER_ENROLLMENT_SECRET` Worker
  secret. Ownership is never granted by email matching.
