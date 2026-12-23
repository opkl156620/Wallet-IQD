# WASLAYN Admin — Native Android APK

Owner-only administration app. No WebView, no browser, no admin website.

- Auth: password + server-verified TOTP (MFA) against `waslayn-api`.
- Screens: dashboard, KYC queue, deposits, withdrawals, users, products,
  channels, fees, support, audit log.
- `API_BASE_URL` comes from the `API_BASE_URL` GitHub secret in CI
  (`-PapiBaseUrl=...`) or `local.properties` for local builds.
- Build: `./gradlew assembleDebug` — or GitHub Actions **Build Admin APK**.
- Requires the backend to be deployed with `backend/wrangler.toml`
  (D1 `waslayn-db`, migration `0004_admin.sql` applied, `OWNER_EMAIL` set).
