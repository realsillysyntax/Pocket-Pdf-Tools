-- Pocket PDF AdMob Rewarded Ad Server-Side Verification (SSV) Tables
-- Zero-login architecture: session capability tokens stored ONLY as SHA-256 hex digests.

CREATE TABLE IF NOT EXISTS reward_ad_sessions (
  session_id TEXT PRIMARY KEY,
  session_nonce TEXT UNIQUE NOT NULL,
  session_token_hash TEXT NOT NULL,
  ad_unit_id TEXT NOT NULL,
  target_id TEXT NOT NULL,
  credits_amount INTEGER NOT NULL DEFAULT 50,
  status TEXT NOT NULL DEFAULT 'pending',
  ssv_transaction_id TEXT UNIQUE,
  reward_item TEXT,
  reward_amount INTEGER,
  ssv_verified_at_ms INTEGER,
  claimed_at_ms INTEGER,
  created_at_ms INTEGER NOT NULL,
  expires_at_ms INTEGER NOT NULL,
  updated_at_ms INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_reward_ad_sessions_expires_at
  ON reward_ad_sessions (expires_at_ms);

CREATE TABLE IF NOT EXISTS admob_ssv_events (
  transaction_id TEXT PRIMARY KEY,
  session_nonce TEXT NOT NULL,
  ad_unit TEXT NOT NULL,
  key_id TEXT NOT NULL,
  reward_item TEXT,
  reward_amount INTEGER NOT NULL,
  timestamp_ms INTEGER NOT NULL,
  verified_at_ms INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_admob_ssv_events_nonce
  ON admob_ssv_events (session_nonce);

CREATE TABLE IF NOT EXISTS admob_verifier_keys_cache (
  key_id TEXT PRIMARY KEY,
  pem TEXT NOT NULL,
  base64_spki TEXT NOT NULL,
  fetched_at_ms INTEGER NOT NULL,
  expires_at_ms INTEGER NOT NULL
);
