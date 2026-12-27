# Pocket PDF — Cloudflare Worker + D1 SupportKori Backend (Free Plan)

Login-free, zero-cost donation verification backend using Cloudflare Workers + Cloudflare D1.

## Endpoints
- `POST /supportkoriWebhook` (and `POST /webhook/supportkori`) — verifies `X-SupportKori-Signature` (HMAC-SHA256 over raw body), enforces replay window (`300s`), `livemode = true`, creator slug (`lynxia`), event (`support.created`), and D1 idempotency (`event_id`, `delivery_id`).
- `POST /createSupportSession` — creates a login-free session (`sessionId`) and returns a one-time 256-bit `sessionToken` (stored in D1 only as `SHA-256(sessionToken)`).
- `GET /getSupportTransactionStatus?session_id=...` — requires `Authorization: Bearer <sessionToken>`.
- `POST /getVerifiedSupportHistory` (or `GET` with Bearer + `session_id`) — returns only non-PII receipts verified for the caller's owned capability tokens.
- `GET /health` — service health check.

## Free-Tier Setup & Deployment
From inside `cloudflare-worker/`:

```bash
npm install
npx wrangler login
npx wrangler d1 migrations apply pocket-pdf-support --remote
npx wrangler secret put SUPPORTKORI_WEBHOOK_SECRET
npx wrangler deploy
```

Never place `SUPPORTKORI_WEBHOOK_SECRET` or `SUPPORTKORI_API_KEY` into `wrangler.toml` or commit `.dev.vars`.
