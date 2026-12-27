-- Pocket PDF SupportKori Donation Backend (Cloudflare D1 / SQLite)
-- Zero-login architecture: capability tokens stored ONLY as SHA-256 hex digests.
-- Zero-PII guarantee: payer names, emails, phones, and billing metadata are NEVER stored.

CREATE TABLE IF NOT EXISTS support_sessions (
  session_id TEXT PRIMARY KEY,
  session_token_hash TEXT NOT NULL,
  provider_id TEXT NOT NULL,
  provider_name TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending',
  verified INTEGER NOT NULL DEFAULT 0,
  event_id TEXT,
  event_type TEXT,
  amount_display TEXT,
  currency TEXT,
  message TEXT NOT NULL,
  verified_at_ms INTEGER,
  created_at_ms INTEGER NOT NULL,
  updated_at_ms INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_support_sessions_updated_at
  ON support_sessions (updated_at_ms DESC);

CREATE TABLE IF NOT EXISTS webhook_events (
  event_id TEXT PRIMARY KEY,
  delivery_id TEXT UNIQUE,
  event_type TEXT NOT NULL,
  provider_id TEXT NOT NULL,
  status TEXT NOT NULL,
  verified INTEGER NOT NULL DEFAULT 0,
  processed_at_ms INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS verified_transactions (
  event_id TEXT PRIMARY KEY,
  provider_id TEXT NOT NULL,
  provider_name TEXT NOT NULL,
  provider_transaction_id TEXT,
  session_id TEXT,
  status TEXT NOT NULL,
  verified INTEGER NOT NULL DEFAULT 0,
  amount_display TEXT,
  currency TEXT,
  verified_at_ms INTEGER,
  created_at_ms INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_verified_transactions_session_id
  ON verified_transactions (session_id);

CREATE TABLE IF NOT EXISTS rate_limits (
  bucket_key TEXT PRIMARY KEY,
  count INTEGER NOT NULL,
  reset_at_ms INTEGER NOT NULL,
  updated_at_ms INTEGER NOT NULL
);
