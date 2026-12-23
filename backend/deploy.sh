#!/usr/bin/env sh
# Deploy waslayn-api safely: D1 migrations FIRST, then the Worker.
# Use this as the "Deploy command" in Cloudflare Git integration:
#   Build command:  npm ci
#   Deploy command:  npm run deploy:full
# (plain `wrangler deploy` does NOT apply D1 migrations.)
set -eu
cd "$(dirname "$0")"
echo "Applying remote D1 migrations (waslayn-db)..."
npx wrangler d1 migrations apply waslayn-db --remote
echo "Deploying Worker (waslayn-api)..."
npx wrangler deploy
