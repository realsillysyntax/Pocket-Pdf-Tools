import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';

import {
  computeHmacSha256Hex,
  sha256Hex,
} from '../dist/providers/supportkori.js';
import { handleWorkerFetch } from '../dist/index.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const MIGRATION_SQL = fs.readFileSync(
  path.join(__dirname, '..', 'migrations', '0001_init.sql'),
  'utf8'
);
const SSV_MIGRATION_SQL = fs.readFileSync(
  path.join(__dirname, '..', 'migrations', '0002_admob_ssv.sql'),
  'utf8'
);

/**
 * Lightweight Cloudflare D1 SQLite adapter backed by Node's real SQLite engine (`node:sqlite`),
 * exercising the actual parameterized SQL queries and migrations against an in-memory DB.
 */
function createD1TestDatabase() {
  const sqlite = new DatabaseSync(':memory:');
  sqlite.exec(MIGRATION_SQL);
  sqlite.exec(SSV_MIGRATION_SQL);

  function toPositionalSql(sql, params) {
    // Convert Cloudflare D1 `?1`, `?2` numbered bindings to standard `?` placeholders in bind order.
    const orderedParams = [];
    const normalizedSql = sql.replace(/\?(\d+)/g, (_, indexStr) => {
      const idx = Number.parseInt(indexStr, 10) - 1;
      orderedParams.push(params[idx] ?? null);
      return '?';
    });
    const finalParams = orderedParams.length > 0 ? orderedParams : params;
    return { normalizedSql, finalParams };
  }

  class D1StatementShim {
    constructor(sql, bound = []) {
      this.sql = sql;
      this.bound = bound;
    }

    bind(...values) {
      return new D1StatementShim(this.sql, values);
    }

    async first() {
      const { normalizedSql, finalParams } = toPositionalSql(this.sql, this.bound);
      const stmt = sqlite.prepare(normalizedSql);
      const row = stmt.get(...finalParams);
      return row ?? null;
    }

    async run() {
      const { normalizedSql, finalParams } = toPositionalSql(this.sql, this.bound);
      const stmt = sqlite.prepare(normalizedSql);
      const res = stmt.run(...finalParams);
      return {
        success: true,
        meta: { changes: Number(res.changes ?? 0) },
      };
    }

    async all() {
      const { normalizedSql, finalParams } = toPositionalSql(this.sql, this.bound);
      const stmt = sqlite.prepare(normalizedSql);
      const results = stmt.all(...finalParams);
      return { results };
    }
  }

  const db = {
    prepare(sql) {
      return new D1StatementShim(sql);
    },
    async batch(statements) {
      const out = [];
      sqlite.exec('BEGIN IMMEDIATE');
      try {
        for (const stmt of statements) {
          out.push(await stmt.run());
        }
        sqlite.exec('COMMIT');
      } catch (err) {
        sqlite.exec('ROLLBACK');
        throw err;
      }
      return out;
    },
  };

  return { db, sqlite };
}

const TEST_SECRET = 'cf_test_supportkori_hmac_secret_2026';

function baseEnv(db, overrides = {}) {
  return {
    DB: db,
    SUPPORTKORI_WEBHOOK_SECRET: TEST_SECRET,
    SUPPORTKORI_EXPECTED_EVENT: 'support.created',
    SUPPORTKORI_CREATOR_SLUG: 'lynxia',
    SUPPORTKORI_REQUIRE_LIVEMODE: 'true',
    SUPPORTKORI_ALLOWED_MAX_AGE_SECONDS: '300',
    ...overrides,
  };
}

async function signedWebhookRequest(payloadObj, opts = {}) {
  const rawString = JSON.stringify(payloadObj);
  const signature =
    opts.signatureOverride !== undefined
      ? opts.signatureOverride
      : await computeHmacSha256Hex(rawString, opts.secret ?? TEST_SECRET);

  const headers = new Headers({
    'Content-Type': 'application/json',
    'CF-Connecting-IP': opts.ip ?? '203.0.113.10',
  });
  if (signature !== null) {
    headers.set('X-SupportKori-Signature', signature);
  }
  if (opts.deliveryId) {
    headers.set('X-SupportKori-Delivery', opts.deliveryId);
  }
  if (opts.timestampHeader !== undefined) {
    headers.set('X-SupportKori-Timestamp', String(opts.timestampHeader));
  }

  return new Request('https://support.pocketpdf.workers.dev/supportkoriWebhook', {
    method: opts.method ?? 'POST',
    headers,
    body: rawString,
  });
}

test('Cloudflare Worker verifies valid HMAC-SHA256 webhook and binds owned session without login', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  // 1. Create zero-login session -> returns capability token, stores only SHA-256 hash in D1
  const createRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'CF-Connecting-IP': '198.51.100.5',
      },
      body: JSON.stringify({ provider_id: 'supportkori' }),
    }),
    env,
    () => now
  );
  assert.equal(createRes.status, 200);
  const createJson = await createRes.json();
  assert.equal(createJson.ok, true);
  assert.match(createJson.sessionId, /^sup_[0-9a-f]{24}$/);
  assert.ok(createJson.sessionToken && createJson.sessionToken.length >= 64);
  assert.equal(createJson.status, 'pending');
  assert.equal(createJson.verified, false);

  // Verify token hash stored in D1, never plaintext token
  const storedSession = sqlite
    .prepare('SELECT session_token_hash FROM support_sessions WHERE session_id = ?')
    .get(createJson.sessionId);
  assert.equal(storedSession.session_token_hash, await sha256Hex(createJson.sessionToken));
  assert.notEqual(storedSession.session_token_hash, createJson.sessionToken);

  // 2. Signed SupportKori support.created webhook with session correlation
  const webhookReq = await signedWebhookRequest({
    event_id: 'evt_cf_valid_001',
    event: 'support.created',
    livemode: true,
    created_at: Math.floor(now / 1000),
    data: {
      creator_slug: 'lynxia',
      client_session: createJson.sessionId,
      transaction_id: 'sk_tx_9001',
      status: 'completed',
      amount_display: '500.00',
      currency: 'BDT',
      supporter_email: 'private@example.com',
      supporter_name: 'Private User',
    },
  });

  const whRes = await handleWorkerFetch(webhookReq, env, () => now);
  assert.equal(whRes.status, 200);
  const whJson = await whRes.json();
  assert.equal(whJson.accepted, true);
  assert.equal(whJson.duplicate, false);
  assert.equal(whJson.verified, true);
  assert.equal(whJson.status, 'successful');
  assert.equal(whJson.linkedSessionId, createJson.sessionId);

  // 3. Authorized status query with sessionToken succeeds and exposes no PII
  const statusRes = await handleWorkerFetch(
    new Request(
      `https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=${createJson.sessionId}`,
      {
        method: 'GET',
        headers: {
          Authorization: `Bearer ${createJson.sessionToken}`,
          'CF-Connecting-IP': '198.51.100.5',
        },
      }
    ),
    env,
    () => now
  );
  assert.equal(statusRes.status, 200);
  assert.equal(statusRes.headers.get('Cache-Control'), 'no-store');
  const statusJson = await statusRes.json();
  assert.equal(statusJson.verified, true);
  assert.equal(statusJson.status, 'successful');
  assert.equal(statusJson.eventId, 'evt_cf_valid_001');
  assert.equal(statusJson.amountDisplay, '500.00');
  assert.equal(statusJson.currency, 'BDT');
  assert.equal('supporter_email' in statusJson, false);
  assert.equal('supporter_name' in statusJson, false);
});

test('Rejects invalid, missing, or tampered webhook signatures with 401 and writes nothing to D1', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  const payload = {
    event_id: 'evt_bad_sig_1',
    event: 'support.created',
    livemode: true,
    data: { creator_slug: 'lynxia', amount: 100, currency: 'BDT' },
  };

  // Missing signature header
  const missingRes = await handleWorkerFetch(
    await signedWebhookRequest(payload, { signatureOverride: null }),
    env,
    () => now
  );
  assert.equal(missingRes.status, 401);

  // Wrong secret signature
  const wrongSecretRes = await handleWorkerFetch(
    await signedWebhookRequest(payload, { secret: 'wrong_secret' }),
    env,
    () => now
  );
  assert.equal(wrongSecretRes.status, 401);

  // Signature generated for one body, then body modified by attacker
  const legitSig = await computeHmacSha256Hex(JSON.stringify(payload), TEST_SECRET);
  const tamperedReq = new Request('https://support.pocketpdf.workers.dev/supportkoriWebhook', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'X-SupportKori-Signature': `sha256=${legitSig}`,
    },
    body: JSON.stringify({
      ...payload,
      data: { ...payload.data, amount: 999999 },
    }),
  });
  const tamperedRes = await handleWorkerFetch(tamperedReq, env, () => now);
  assert.equal(tamperedRes.status, 401);

  const countRow = sqlite.prepare('SELECT COUNT(*) AS cnt FROM verified_transactions').get();
  assert.equal(countRow.cnt, 0);
});

test('Rejects duplicate webhook event_id and delivery_id idempotently without duplicate rows', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  const payload = {
    event_id: 'evt_dup_001',
    event: 'support.created',
    livemode: true,
    created_at: Math.floor(now / 1000),
    data: { creator_slug: 'lynxia', amount_display: '150', currency: 'BDT' },
  };

  const first = await handleWorkerFetch(
    await signedWebhookRequest(payload, { deliveryId: 'deliv_001' }),
    env,
    () => now
  );
  assert.equal(first.status, 200);
  assert.equal((await first.json()).duplicate, false);

  // Same event_id replayed
  const replayEvent = await handleWorkerFetch(
    await signedWebhookRequest(payload, { deliveryId: 'deliv_002' }),
    env,
    () => now
  );
  assert.equal(replayEvent.status, 200);
  assert.equal((await replayEvent.json()).duplicate, true);

  // Different event_id, same X-SupportKori-Delivery header
  const replayDelivery = await handleWorkerFetch(
    await signedWebhookRequest({ ...payload, event_id: 'evt_dup_002' }, { deliveryId: 'deliv_001' }),
    env,
    () => now
  );
  assert.equal(replayDelivery.status, 200);
  assert.equal((await replayDelivery.json()).duplicate, true);

  const txCount = sqlite.prepare('SELECT COUNT(*) AS cnt FROM verified_transactions').get();
  assert.equal(txCount.cnt, 1);
});

test('Handles invalid/missing IDs and enforces 401/403 session ownership & transaction privacy', async () => {
  const { db } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  // Create Session A & Session B
  const sARes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '198.51.100.1' },
      body: JSON.stringify({}),
    }),
    env,
    () => now
  );
  const sA = await sARes.json();

  const sBRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '198.51.100.2' },
      body: JSON.stringify({}),
    }),
    env,
    () => now
  );
  const sB = await sBRes.json();

  // Webhook confirms Session B ONLY
  const whB = await handleWorkerFetch(
    await signedWebhookRequest({
      event_id: 'evt_owner_b',
      event: 'support.created',
      livemode: true,
      created_at: Math.floor(now / 1000),
      data: {
        creator_slug: 'lynxia',
        client_session: sB.sessionId,
        amount_display: '200',
        currency: 'BDT',
      },
    }),
    env,
    () => now
  );
  assert.equal(whB.status, 200);

  // Unauthorized status request without Bearer token -> 401
  const noAuthStatus = await handleWorkerFetch(
    new Request(`https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=${sB.sessionId}`),
    env,
    () => now
  );
  assert.equal(noAuthStatus.status, 401);

  // Session A trying to read Session B -> 403 Forbidden
  const crossSessionStatus = await handleWorkerFetch(
    new Request(`https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=${sB.sessionId}`, {
      headers: { Authorization: `Bearer ${sA.sessionToken}` },
    }),
    env,
    () => now
  );
  assert.equal(crossSessionStatus.status, 403);
  const crossJson = await crossSessionStatus.json();
  assert.equal(crossJson.verified, false);

  // Hijack attempt on Session B via createSupportSession -> 403
  const hijackAttempt = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${sA.sessionToken}`,
      },
      body: JSON.stringify({ session_id: sB.sessionId }),
    }),
    env,
    () => now
  );
  assert.equal(hijackAttempt.status, 403);

  // Invalid session_id format -> 400
  const invalidSessionIdRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=../bad!id', {
      headers: { Authorization: `Bearer ${sA.sessionToken}` },
    }),
    env,
    () => now
  );
  assert.equal(invalidSessionIdRes.status, 400);

  // Non-existent valid-format session_id -> 404
  const missingSessionRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=sup_does_not_exist', {
      headers: { Authorization: `Bearer ${sA.sessionToken}` },
    }),
    env,
    () => now
  );
  assert.equal(missingSessionRes.status, 404);

  // Missing webhook event_id -> 400
  const badWebhookEventId = await handleWorkerFetch(
    await signedWebhookRequest({
      event: 'support.created',
      livemode: true,
      data: { creator_slug: 'lynxia' },
    }),
    env,
    () => now
  );
  assert.equal(badWebhookEventId.status, 400);

  // History isolation: unauthenticated -> 401; Session A cannot see Session B's history
  const noAuthHist = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/getVerifiedSupportHistory', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ sessions: [] }),
    }),
    env,
    () => now
  );
  assert.equal(noAuthHist.status, 401);

  const tamperedHist = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/getVerifiedSupportHistory', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sessions: [{ sessionId: sB.sessionId, sessionToken: sA.sessionToken }],
      }),
    }),
    env,
    () => now
  );
  assert.equal(tamperedHist.status, 403);

  const ownedHistA = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/getVerifiedSupportHistory', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sessions: [
          { sessionId: sA.sessionId, sessionToken: sA.sessionToken },
          { sessionId: sB.sessionId, sessionToken: 'tampered_token_value_1234567890abcdef1234' },
        ],
      }),
    }),
    env,
    () => now
  );
  assert.equal(ownedHistA.status, 200);
  const ownedHistJson = await ownedHistA.json();
  assert.equal(ownedHistJson.items.length, 0);

  const ownedHistB = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/getVerifiedSupportHistory', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        sessions: [{ sessionId: sB.sessionId, sessionToken: sB.sessionToken }],
      }),
    }),
    env,
    () => now
  );
  assert.equal(ownedHistB.status, 200);
  const ownedHistBJson = await ownedHistB.json();
  assert.equal(ownedHistBJson.items.length, 1);
  assert.equal(ownedHistBJson.items[0].eventId, 'evt_owner_b');
});

test('Covers pending, successful, failed, cancelled, verification_required, and unlinked webhook isolation', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  async function createAndDeliver(statusValue, idx) {
    const cRes = await handleWorkerFetch(
      new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: '{}',
      }),
      env,
      () => now
    );
    const created = await cRes.json();
    const wh = await handleWorkerFetch(
      await signedWebhookRequest({
        event_id: `evt_state_${idx}`,
        event: 'support.created',
        livemode: true,
        created_at: Math.floor(now / 1000),
        data: {
          creator_slug: 'lynxia',
          client_session: created.sessionId,
          status: statusValue,
          amount_display: '10',
          currency: 'USD',
        },
      }),
      env,
      () => now
    );
    assert.equal(wh.status, 200);

    const stRes = await handleWorkerFetch(
      new Request(
        `https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=${created.sessionId}`,
        { headers: { Authorization: `Bearer ${created.sessionToken}` } }
      ),
      env,
      () => now
    );
    return await stRes.json();
  }

  const pendingState = await createAndDeliver('pending', 1);
  assert.equal(pendingState.status, 'pending');
  assert.equal(pendingState.verified, false);

  const failedState = await createAndDeliver('failed', 2);
  assert.equal(failedState.status, 'failed');
  assert.equal(failedState.verified, false);

  const cancelledState = await createAndDeliver('cancelled', 3);
  assert.equal(cancelledState.status, 'cancelled');
  assert.equal(cancelledState.verified, false);

  const verReqState = await createAndDeliver('verification_required', 4);
  assert.equal(verReqState.status, 'verification_required');
  assert.equal(verReqState.verified, false);

  const okState = await createAndDeliver('successful', 5);
  assert.equal(okState.status, 'successful');
  assert.equal(okState.verified, true);

  // Unlinked creator-page SupportKori webhook (no session_id in payload) MUST NOT guess or match unrelated pending sessions
  const orphanSessionRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env,
    () => now
  );
  const orphanSession = await orphanSessionRes.json();

  const unlinkedWhRes = await handleWorkerFetch(
    await signedWebhookRequest({
      event_id: 'evt_unlinked_tip',
      event: 'support.created',
      livemode: true,
      created_at: Math.floor(now / 1000),
      data: {
        creator_slug: 'lynxia',
        amount_display: '300',
        currency: 'BDT',
      },
    }),
    env,
    () => now
  );
  assert.equal(unlinkedWhRes.status, 200);
  const unlinkedWhJson = await unlinkedWhRes.json();
  assert.equal(unlinkedWhJson.linkedSessionId, null);

  const orphanStatusAfter = await (
    await handleWorkerFetch(
      new Request(
        `https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=${orphanSession.sessionId}`,
        { headers: { Authorization: `Bearer ${orphanSession.sessionToken}` } }
      ),
      env,
      () => now
    )
  ).json();
  assert.equal(orphanStatusAfter.verified, false);
  assert.equal(orphanStatusAfter.status, 'pending');

  const storedUnlinked = sqlite
    .prepare('SELECT session_id, verified FROM verified_transactions WHERE event_id = ?')
    .get('evt_unlinked_tip');
  assert.equal(storedUnlinked.session_id, null);
  assert.equal(storedUnlinked.verified, 1);
});

test('Downgrades successful claim to verification_required when optional verification API fails', async () => {
  const { db } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const originalFetch = globalThis.fetch;

  globalThis.fetch = async () =>
    new Response(JSON.stringify({ error: 'upstream unavailable' }), { status: 503 });

  try {
    const env = baseEnv(db, {
      SUPPORTKORI_VERIFY_API_URL: 'https://verify.supportkori.example/check',
      SUPPORTKORI_API_KEY: 'api_key_placeholder',
    });

    const created = await (
      await handleWorkerFetch(
        new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: '{}',
        }),
        env,
        () => now
      )
    ).json();

    const whRes = await handleWorkerFetch(
      await signedWebhookRequest({
        event_id: 'evt_api_fail_1',
        event: 'support.created',
        livemode: true,
        created_at: Math.floor(now / 1000),
        data: {
          creator_slug: 'lynxia',
          client_session: created.sessionId,
          transaction_id: 'tx_check_fail',
          status: 'successful',
        },
      }),
      env,
      () => now
    );
    const whJson = await whRes.json();
    assert.equal(whRes.status, 200);
    assert.equal(whJson.status, 'verification_required');
    assert.equal(whJson.verified, false);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('Enforces replay timestamps, livemode, creator check, event type, rate limits, and fails closed on DB errors', async () => {
  const { db } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  // Stale replay (> 300s old) -> 400
  const staleRes = await handleWorkerFetch(
    await signedWebhookRequest(
      {
        event_id: 'evt_stale_1',
        event: 'support.created',
        livemode: true,
        created_at: Math.floor((now - 400_000) / 1000),
        data: { creator_slug: 'lynxia' },
      },
      { timestampHeader: Math.floor((now - 400_000) / 1000) }
    ),
    env,
    () => now
  );
  assert.equal(staleRes.status, 400);

  // Test mode (livemode: false) -> 202 ignored, not verified
  const testModeRes = await handleWorkerFetch(
    await signedWebhookRequest({
      event_id: 'evt_test_mode',
      event: 'support.created',
      livemode: false,
      created_at: Math.floor(now / 1000),
      data: { creator_slug: 'lynxia' },
    }),
    env,
    () => now
  );
  assert.equal(testModeRes.status, 202);
  assert.equal((await testModeRes.json()).verified, false);

  // Wrong creator slug -> 403
  const wrongCreatorRes = await handleWorkerFetch(
    await signedWebhookRequest({
      event_id: 'evt_wrong_creator',
      event: 'support.created',
      livemode: true,
      created_at: Math.floor(now / 1000),
      data: { creator_slug: 'someone_else' },
    }),
    env,
    () => now
  );
  assert.equal(wrongCreatorRes.status, 403);

  // Wrong event type -> 202 ignored
  const wrongTypeRes = await handleWorkerFetch(
    await signedWebhookRequest({
      event_id: 'evt_wrong_type',
      event: 'support.refunded',
      livemode: true,
      created_at: Math.floor(now / 1000),
      data: { creator_slug: 'lynxia' },
    }),
    env,
    () => now
  );
  assert.equal(wrongTypeRes.status, 202);

  // Rate limiting on /createSupportSession (> 20/min from same IP) -> 429
  let hit429 = false;
  for (let i = 0; i < 25; i += 1) {
    const res = await handleWorkerFetch(
      new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '198.51.100.99' },
        body: '{}',
      }),
      env,
      () => now
    );
    if (res.status === 429) {
      hit429 = true;
      assert.ok(Number(res.headers.get('Retry-After')) >= 1);
      break;
    }
  }
  assert.equal(hit429, true);

  // Fail closed when D1 throws -> 500 JSON error without stack trace leak
  const brokenEnv = baseEnv({
    prepare() {
      throw new Error('D1 unreachable');
    },
    async batch() {
      throw new Error('D1 unreachable');
    },
  });
  const dbFailRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: '{}',
    }),
    brokenEnv,
    () => now
  );
  assert.equal(dbFailRes.status, 500);
  const dbFailJson = await dbFailRes.json();
  assert.equal(dbFailJson.ok, false);
  assert.equal(dbFailJson.error, 'Internal support service error.');
});

test('GET /health works without SUPPORTKORI_WEBHOOK_SECRET and missing secret fails closed without verifying donations', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;

  // Omit SUPPORTKORI_WEBHOOK_SECRET completely
  const envNoSecret = baseEnv(db, { SUPPORTKORI_WEBHOOK_SECRET: undefined });

  const healthRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/health', { method: 'GET' }),
    envNoSecret,
    () => now
  );
  assert.equal(healthRes.status, 200);
  const healthJson = await healthRes.json();
  assert.equal(healthJson.ok, true);
  assert.equal(healthJson.service, 'pocket-pdf-support-worker');

  // Create a pending session
  const sessionRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createSupportSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '198.51.100.77' },
      body: '{}',
    }),
    envNoSecret,
    () => now
  );
  assert.equal(sessionRes.status, 200);
  const sessionJson = await sessionRes.json();

  // Attempt webhook verification while secret is missing or whitespace (with forged signature and without signature)
  for (const [badSecretEnv, sigOverride] of [
    [envNoSecret, '0'.repeat(64)],
    [baseEnv(db, { SUPPORTKORI_WEBHOOK_SECRET: '   ' }), null],
  ]) {
    const whRes = await handleWorkerFetch(
      await signedWebhookRequest(
        {
          event_id: 'evt_missing_secret_1',
          event: 'support.created',
          livemode: true,
          created_at: Math.floor(now / 1000),
          data: {
            creator_slug: 'lynxia',
            client_session: sessionJson.sessionId,
            status: 'successful',
            amount_display: '999',
            currency: 'USD',
          },
        },
        { signatureOverride: sigOverride }
      ),
      badSecretEnv,
      () => now
    );
    assert.equal(whRes.status, 500);
    const whJson = await whRes.json();
    assert.equal(whJson.accepted, false);
  }

  // Session remains pending & unverified, and zero transactions exist in D1
  const statusRes = await handleWorkerFetch(
    new Request(
      `https://support.pocketpdf.workers.dev/getSupportTransactionStatus?session_id=${sessionJson.sessionId}`,
      { headers: { Authorization: `Bearer ${sessionJson.sessionToken}` } }
    ),
    envNoSecret,
    () => now
  );
  assert.equal(statusRes.status, 200);
  const statusJson = await statusRes.json();
  assert.equal(statusJson.verified, false);
  assert.equal(statusJson.status, 'pending');

  const txCount = sqlite.prepare('SELECT COUNT(*) AS cnt FROM verified_transactions').get();
  assert.equal(txCount.cnt, 0);
});

test('Emits secret-free non-PII diagnostic logs for unexpected_event_type, livemode_required (false and missing), and live persistence', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  const capturedLogs = [];
  const origConsoleInfo = console.info;
  console.info = (...args) => {
    capturedLogs.push(args.map((a) => String(a)).join(' '));
  };

  try {
    // 1. unexpected_event_type -> HTTP 202 ignored, structured diagnostic log, zero D1 transaction rows
    const unexpectedTypeReq = await signedWebhookRequest({
      event_id: 'evt_diag_unexpected_type',
      event: 'webhook.test',
      livemode: false,
      created_at: Math.floor(now / 1000),
      data: {
        creator_slug: 'lynxia',
        supporter_name: 'Secret Payer',
        supporter_email: 'payer@example.com',
        supporter_phone: '+8801700000000',
        amount_display: '100',
      },
    });
    const unexpectedSig = unexpectedTypeReq.headers.get('X-SupportKori-Signature');
    const unexpectedRes = await handleWorkerFetch(unexpectedTypeReq, env, () => now);
    assert.equal(unexpectedRes.status, 202);
    const unexpectedBody = await unexpectedRes.json();
    assert.equal(unexpectedBody.accepted, false);
    assert.equal(unexpectedBody.ignored, true);
    assert.equal(unexpectedBody.reason, 'unexpected_event_type');

    // 2a. livemode: false -> HTTP 202 ignored with livemode: false
    const testFalseRes = await handleWorkerFetch(
      await signedWebhookRequest({
        event_id: 'evt_diag_livemode_false',
        event: 'support.created',
        livemode: false,
        created_at: Math.floor(now / 1000),
        data: {
          creator_slug: 'lynxia',
          supporter_email: 'payer@example.com',
        },
      }),
      env,
      () => now
    );
    assert.equal(testFalseRes.status, 202);
    const testFalseBody = await testFalseRes.json();
    assert.equal(testFalseBody.accepted, false);
    assert.equal(testFalseBody.reason, 'livemode_required');

    // 2b. omitted livemode -> HTTP 202 ignored with livemode: 'missing'
    const testMissingRes = await handleWorkerFetch(
      await signedWebhookRequest({
        event_id: 'evt_diag_livemode_missing',
        event: 'support.created',
        created_at: Math.floor(now / 1000),
        data: {
          creator_slug: 'lynxia',
          supporter_phone: '+8801700000000',
        },
      }),
      env,
      () => now
    );
    assert.equal(testMissingRes.status, 202);
    const testMissingBody = await testMissingRes.json();
    assert.equal(testMissingBody.accepted, false);
    assert.equal(testMissingBody.reason, 'livemode_required');

    // Neither ignored event wrote to verified_transactions
    const countBeforeLive = sqlite.prepare('SELECT COUNT(*) AS cnt FROM verified_transactions').get();
    assert.equal(countBeforeLive.cnt, 0);

    // 3. Valid live event still verifies and persists normally
    const liveRes = await handleWorkerFetch(
      await signedWebhookRequest({
        event_id: 'evt_diag_live_ok',
        event: 'support.created',
        livemode: true,
        created_at: Math.floor(now / 1000),
        data: {
          creator_slug: 'lynxia',
          status: 'successful',
          amount_display: '250',
          currency: 'BDT',
          supporter_name: 'Secret Payer',
          supporter_email: 'payer@example.com',
        },
      }),
      env,
      () => now
    );
    assert.equal(liveRes.status, 200);
    const liveBody = await liveRes.json();
    assert.equal(liveBody.accepted, true);
    assert.equal(liveBody.verified, true);
    assert.equal(liveBody.status, 'successful');

    const countAfterLive = sqlite.prepare('SELECT COUNT(*) AS cnt FROM verified_transactions').get();
    assert.equal(countAfterLive.cnt, 1);

    // Assert structured JSON diagnostic log entries & absence of secrets/signatures/PII/raw bodies
    assert.equal(capturedLogs.length, 4);
    const parsedLogs = capturedLogs.map((line) => JSON.parse(line));

    assert.equal(parsedLogs[0].component, 'supportkori_webhook');
    assert.equal(parsedLogs[0].outcome, 'ignored_unexpected_event_type');
    assert.equal(parsedLogs[0].reason, 'unexpected_event_type');
    assert.equal(parsedLogs[0].statusCode, 202);
    assert.equal(parsedLogs[0].eventType, 'webhook.test');
    assert.equal(parsedLogs[0].livemode, false);
    assert.equal(parsedLogs[0].creatorSlug, 'lynxia');
    assert.equal(parsedLogs[0].structureDiagnostics.creatorPaths['data.creator_slug'].exists, true);
    assert.equal(parsedLogs[0].structureDiagnostics.creatorPaths['data.creator_slug'].type, 'string');
    assert.equal(parsedLogs[0].structureDiagnostics.hasSessionReference, false);

    assert.equal(parsedLogs[1].component, 'supportkori_webhook');
    assert.equal(parsedLogs[1].outcome, 'ignored_livemode_required');
    assert.equal(parsedLogs[1].reason, 'livemode_required');
    assert.equal(parsedLogs[1].statusCode, 202);
    assert.equal(parsedLogs[1].eventType, 'support.created');
    assert.equal(parsedLogs[1].livemode, false);
    assert.equal(parsedLogs[1].creatorSlug, 'lynxia');
    assert.equal(parsedLogs[1].structureDiagnostics.creatorPaths['data.creator_slug'].type, 'string');

    assert.equal(parsedLogs[2].component, 'supportkori_webhook');
    assert.equal(parsedLogs[2].outcome, 'ignored_livemode_required');
    assert.equal(parsedLogs[2].reason, 'livemode_required');
    assert.equal(parsedLogs[2].statusCode, 202);
    assert.equal(parsedLogs[2].eventType, 'support.created');
    assert.equal(parsedLogs[2].livemode, 'missing');
    assert.equal(parsedLogs[2].creatorSlug, 'lynxia');

    assert.equal(parsedLogs[3].component, 'supportkori_webhook');
    assert.equal(parsedLogs[3].outcome, 'persisted');
    assert.equal(parsedLogs[3].statusCode, 200);
    assert.equal(parsedLogs[3].eventType, 'support.created');
    assert.equal(parsedLogs[3].livemode, true);
    assert.equal(parsedLogs[3].creatorSlug, 'lynxia');
    assert.equal(parsedLogs[3].processingStatus, 'successful');
    assert.equal(parsedLogs[3].verified, true);
    assert.equal(parsedLogs[3].structureDiagnostics.creatorPaths['data.creator_slug'].exists, true);
    assert.equal(parsedLogs[3].structureDiagnostics.hasSessionReference, false);

    const combinedLogs = capturedLogs.join('\n');
    for (const forbidden of [
      TEST_SECRET,
      unexpectedSig,
      'Secret Payer',
      'payer@example.com',
      '+8801700000000',
      'evt_diag_unexpected_type',
      'amount_display',
      'supporter_email',
      'supporter_phone',
      'supporter_name',
    ]) {
      assert.equal(combinedLogs.includes(forbidden), false);
    }
  } finally {
    console.info = origConsoleInfo;
  }
});

test('post-HMAC structureDiagnostics inspects predefined creator/session paths without exposing values, arbitrary keys, or invalid-sig payloads', async () => {
  const { db, sqlite } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const env = baseEnv(db);

  const capturedLogs = [];
  const origConsoleInfo = console.info;
  console.info = (...args) => {
    capturedLogs.push(args.map((a) => String(a)).join(' '));
  };

  try {
    // 1. Invalid HMAC signature must NEVER parse or emit structureDiagnostics
    const badSigRes = await handleWorkerFetch(
      await signedWebhookRequest(
        {
          event_id: 'evt_bad_sig_probe',
          event: 'support.created',
          livemode: true,
          created_at: Math.floor(now / 1000),
          pageSlug: 'unverified_page_slug',
          data: {
            pageSlug: 'unverified_data_page_slug',
            client_session: 'sup_unverified_1234',
          },
        },
        { signatureOverride: 'deadbeef'.repeat(8) }
      ),
      env,
      () => now
    );
    assert.equal(badSigRes.status, 401);
    assert.equal(capturedLogs.length, 1);
    const badSigLog = JSON.parse(capturedLogs[0]);
    assert.equal(badSigLog.outcome, 'invalid_signature');
    assert.equal(badSigLog.structureDiagnostics, undefined);

    // 2. Genuine HMAC-verified live support.created with missing standard creator fields still rejects 403,
    //    logs predefined candidate path types + session reference boolean, and leaks zero values/arbitrary keys.
    const sensitiveCreatorSlugVal = 'SecretCreatorAliasValue99';
    const sensitiveSessionId = 'sup_live_session_987654';
    const sensitiveSigPayload = {
      event_id: 'evt_live_missing_creator',
      event: 'support.created',
      livemode: true,
      created_at: Math.floor(now / 1000),
      creator: {
        slug: sensitiveCreatorSlugVal,
        id: 4242,
      },
      pageSlug: 'TopPageAliasValue',
      arbitraryRootSecretKey: 'ArbitraryRootSecretValue',
      data: {
        creatorSlug: 'CamelCreatorValue',
        recipient: { slug: 'RecipientSlugValue' },
        page: { slug: 'NestedPageSlugValue' },
        supporter_email: 'private.donor@example.org',
        supporter_phone: '+8801999888777',
        metadata: {
          arbitraryMetadataKey: 'ArbitraryMetadataSecretValue',
          client_session: sensitiveSessionId,
          internal_token: 'tok_super_secret_999',
        },
      },
    };
    const rawBodyStr = JSON.stringify(sensitiveSigPayload);
    const validSig = await computeHmacSha256Hex(rawBodyStr, TEST_SECRET);

    const probeRes = await handleWorkerFetch(
      await signedWebhookRequest(sensitiveSigPayload, { signatureOverride: validSig }),
      env,
      () => now
    );
    assert.equal(probeRes.status, 403);
    const probeJson = await probeRes.json();
    assert.equal(probeJson.accepted, false);
    assert.equal(probeJson.error, 'Creator identity mismatch.');

    assert.equal(capturedLogs.length, 2);
    const probeLog = JSON.parse(capturedLogs[1]);
    assert.equal(probeLog.outcome, 'rejected_creator_mismatch');
    assert.equal(probeLog.statusCode, 403);
    assert.equal(probeLog.eventType, 'support.created');
    assert.equal(probeLog.livemode, true);
    assert.equal(probeLog.creatorSlug, 'missing');

    const diag = probeLog.structureDiagnostics;
    assert.ok(diag);
    assert.equal(diag.hasSessionReference, true);

    assert.deepEqual(diag.creatorPaths['root.creator'], { exists: true, type: 'object' });
    assert.deepEqual(diag.creatorPaths['root.creator.slug'], { exists: true, type: 'string' });
    assert.deepEqual(diag.creatorPaths['root.creator.id'], { exists: true, type: 'number' });
    assert.deepEqual(diag.creatorPaths['root.creator.username'], { exists: false, type: 'absent' });
    assert.deepEqual(diag.creatorPaths['root.pageSlug'], { exists: true, type: 'string' });
    assert.deepEqual(diag.creatorPaths['data.creatorSlug'], { exists: true, type: 'string' });
    assert.deepEqual(diag.creatorPaths['data.recipient.slug'], { exists: true, type: 'string' });
    assert.deepEqual(diag.creatorPaths['data.page.slug'], { exists: true, type: 'string' });
    assert.deepEqual(diag.creatorPaths['data.metadata'], { exists: true, type: 'object' });
    assert.deepEqual(diag.creatorPaths['data.creator_slug'], { exists: false, type: 'absent' });

    assert.deepEqual(diag.sessionPaths['data.metadata.client_session'], {
      exists: true,
      type: 'string',
    });
    assert.deepEqual(diag.sessionPaths['data.client_session'], { exists: false, type: 'absent' });
    assert.deepEqual(diag.sessionPaths['root.session_id'], { exists: false, type: 'absent' });

    // 3. No session reference + primitive string creator value in data.creator -> still rejects 403 & reports type
    const stringCreatorRes = await handleWorkerFetch(
      await signedWebhookRequest({
        event_id: 'evt_live_string_creator',
        event: 'support.created',
        livemode: true,
        created_at: Math.floor(now / 1000),
        data: {
          creator: 'lynxia',
          metadata: null,
        },
      }),
      env,
      () => now
    );
    assert.equal(stringCreatorRes.status, 403);
    assert.equal(capturedLogs.length, 3);
    const stringCreatorLog = JSON.parse(capturedLogs[2]);
    assert.equal(stringCreatorLog.outcome, 'rejected_creator_mismatch');
    assert.equal(stringCreatorLog.creatorSlug, 'missing');
    assert.equal(stringCreatorLog.structureDiagnostics.hasSessionReference, false);
    assert.deepEqual(stringCreatorLog.structureDiagnostics.creatorPaths['data.creator'], {
      exists: true,
      type: 'string',
    });
    assert.deepEqual(stringCreatorLog.structureDiagnostics.creatorPaths['data.metadata'], {
      exists: true,
      type: 'null',
    });

    // Neither probe wrote any unverified record to D1
    const txCount = sqlite.prepare('SELECT COUNT(*) AS cnt FROM verified_transactions').get();
    assert.equal(txCount.cnt, 0);

    // Ensure ZERO secrets, signatures, tokens, PII, raw values, or arbitrary key names appeared in logs
    const allLogs = capturedLogs.join('\n');
    for (const forbidden of [
      TEST_SECRET,
      validSig,
      sensitiveCreatorSlugVal,
      '4242',
      'TopPageAliasValue',
      'CamelCreatorValue',
      'RecipientSlugValue',
      'NestedPageSlugValue',
      'private.donor@example.org',
      '+8801999888777',
      sensitiveSessionId,
      'tok_super_secret_999',
      'arbitraryRootSecretKey',
      'ArbitraryRootSecretValue',
      'arbitraryMetadataKey',
      'ArbitraryMetadataSecretValue',
      'internal_token',
      'supporter_email',
      'supporter_phone',
      'unverified_page_slug',
      'sup_unverified_1234',
    ]) {
      assert.equal(allLogs.includes(forbidden), false, `Logs must never contain "${forbidden}"`);
    }
  } finally {
    console.info = origConsoleInfo;
  }
});

// =========================================================================
// AdMob SSV ECDSA P-256 Cryptographic Verification & Claim Gating Tests
// =========================================================================

function encodeP1363ToDer(p1363Bytes) {
  const rRaw = p1363Bytes.slice(0, 32);
  const sRaw = p1363Bytes.slice(32, 64);
  function encodeInt(buf) {
    let i = 0;
    while (i < buf.length - 1 && buf[i] === 0) i += 1;
    let trimmed = buf.slice(i);
    if ((trimmed[0] & 0x80) !== 0) {
      trimmed = Uint8Array.from([0x00, ...trimmed]);
    }
    return Uint8Array.from([0x02, trimmed.length, ...trimmed]);
  }
  const rDer = encodeInt(rRaw);
  const sDer = encodeInt(sRaw);
  const bodyLen = rDer.length + sDer.length;
  return Uint8Array.from([0x30, bodyLen, ...rDer, ...sDer]);
}

function toBase64Url(bytes) {
  return Buffer.from(bytes)
    .toString('base64')
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/g, '');
}

async function createEcdsaKeyFixture(keyId = '3335741209') {
  const keyPair = await crypto.subtle.generateKey(
    { name: 'ECDSA', namedCurve: 'P-256' },
    true,
    ['sign', 'verify']
  );
  const spki = new Uint8Array(await crypto.subtle.exportKey('spki', keyPair.publicKey));
  const base64Spki = Buffer.from(spki).toString('base64');
  const verifierKeys = [{ keyId, pem: '', base64: base64Spki }];
  return {
    keyId,
    privateKey: keyPair.privateKey,
    keyFetcher: async () => verifierKeys,
  };
}

async function buildSignedAdMobSsvUrl({
  privateKey,
  keyId,
  adUnit = 'ca-app-pub-1921514214121911/2538461907',
  customData,
  rewardAmount = '50',
  rewardItem = 'credits',
  timestampSec,
  transactionId,
}) {
  const baseParams = [
    ['ad_network', '5450213213286189855'],
    ['ad_unit', adUnit],
    ['custom_data', customData],
    ['reward_amount', String(rewardAmount)],
    ['reward_item', rewardItem],
    ['timestamp', String(timestampSec)],
    ['transaction_id', transactionId],
  ];
  // Google AdMob SSV signs the exact raw UTF-8 query string prior to &signature=
  const encodedQuery = baseParams
    .map(([k, v]) => `${k}=${encodeURIComponent(v)}`)
    .join('&');
  const p1363Sig = new Uint8Array(
    await crypto.subtle.sign(
      { name: 'ECDSA', hash: 'SHA-256' },
      privateKey,
      new TextEncoder().encode(encodedQuery)
    )
  );
  const derSig = encodeP1363ToDer(p1363Sig);
  const sigB64Url = toBase64Url(derSig);
  return `https://support.pocketpdf.workers.dev/admobSsvCallback?${encodedQuery}&signature=${encodeURIComponent(sigB64Url)}&key_id=${encodeURIComponent(keyId)}`;
}

test('AdMob SSV verifies Google ECDSA P-256 signature, gates session claim, and blocks replays/forgeries', async () => {
  const { db } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const fixture = await createEcdsaKeyFixture('3335741209');
  const env = baseEnv(db, {
    ADMOB_EXPECTED_AD_UNIT_ID: 'ca-app-pub-1921514214121911/2538461907',
    ADMOB_SSV_ALLOWED_MAX_AGE_SECONDS: '900',
  });

  // 1. Prepare a signed-session binding for Wallet Credits
  const createRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createRewardAdSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '198.51.100.10' },
      body: JSON.stringify({
        ad_unit_id: 'ca-app-pub-1921514214121911/2538461907',
        target_id: 'UNIFIED_CREDITS',
      }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(createRes.status, 200);
  const session = await createRes.json();
  assert.equal(session.ok, true);
  assert.match(session.sessionId, /^rew_[0-9a-f]{24}$/);
  assert.equal(session.customData, `pocketpdf.UNIFIED_CREDITS.${session.sessionNonce}`);

  // 2. Client attempting to claim BEFORE SSV callback is pending (202, granted=false)
  const prematureClaim = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/claimRewardAdSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${session.sessionToken}`,
      },
      body: JSON.stringify({ session_id: session.sessionId }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(prematureClaim.status, 202);
  assert.equal((await prematureClaim.json()).granted, false);

  // 3. Deliver genuine AdMob ECDSA-signed SSV callback
  const ssvUrl = await buildSignedAdMobSsvUrl({
    privateKey: fixture.privateKey,
    keyId: fixture.keyId,
    customData: session.customData,
    timestampSec: Math.floor(now / 1000),
    transactionId: 'admob_tx_valid_1001',
  });
  const ssvRes = await handleWorkerFetch(
    new Request(ssvUrl, { method: 'GET', headers: { 'CF-Connecting-IP': '74.125.0.1' } }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(ssvRes.status, 200);
  const ssvJson = await ssvRes.json();
  assert.equal(ssvJson.accepted, true);
  assert.equal(ssvJson.verified, true);
  assert.equal(ssvJson.duplicate, false);

  // 4. Duplicate SSV callback with same transaction_id is idempotent (duplicate=true)
  const dupSsvRes = await handleWorkerFetch(
    new Request(ssvUrl, { method: 'GET', headers: { 'CF-Connecting-IP': '74.125.0.1' } }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(dupSsvRes.status, 200);
  assert.equal((await dupSsvRes.json()).duplicate, true);

  // 5. Claim without Bearer token or with wrong token -> 401 / 403
  const unauthClaim = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/claimRewardAdSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ session_id: session.sessionId }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(unauthClaim.status, 401);

  const wrongTokenClaim = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/claimRewardAdSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer wrong_token_value_1234567890abcdef',
      },
      body: JSON.stringify({ session_id: session.sessionId }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(wrongTokenClaim.status, 403);

  // 6. Legitimate claim succeeds once and grants credits, second claim returns 409 already_claimed
  const okClaim = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/claimRewardAdSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${session.sessionToken}`,
      },
      body: JSON.stringify({ session_id: session.sessionId }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(okClaim.status, 200);
  const okClaimJson = await okClaim.json();
  assert.equal(okClaimJson.granted, true);
  assert.equal(okClaimJson.transactionId, 'admob_tx_valid_1001');
  assert.equal(okClaimJson.creditsGranted, 50);

  const replayClaim = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/claimRewardAdSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${session.sessionToken}`,
      },
      body: JSON.stringify({ session_id: session.sessionId }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(replayClaim.status, 409);
  assert.equal((await replayClaim.json()).granted, false);
});

test('AdMob SSV rejects tampered query params, unknown key_id, wrong ad_unit, and stale timestamps', async () => {
  const { db } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  const fixture = await createEcdsaKeyFixture('3335741209');
  const env = baseEnv(db, {
    ADMOB_EXPECTED_AD_UNIT_ID: 'ca-app-pub-1921514214121911/2538461907',
    ADMOB_SSV_ALLOWED_MAX_AGE_SECONDS: '900',
  });

  const createRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/createRewardAdSession', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': '198.51.100.20' },
      body: JSON.stringify({ target_id: 'THEME_NOCTURNE_GOUACHE' }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  const session = await createRes.json();

  // 1. Tampered reward_amount after valid signing -> 401 Invalid ECDSA signature
  const validUrl = await buildSignedAdMobSsvUrl({
    privateKey: fixture.privateKey,
    keyId: fixture.keyId,
    customData: session.customData,
    timestampSec: Math.floor(now / 1000),
    transactionId: 'admob_tx_tamper_1',
  });
  const tamperedUrl = validUrl.replace('reward_amount=50', 'reward_amount=9999');
  const tamperRes = await handleWorkerFetch(
    new Request(tamperedUrl),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(tamperRes.status, 401);

  // 2. Unknown key_id -> 401
  const unknownKeyUrl = validUrl.replace(`key_id=${fixture.keyId}`, 'key_id=9999999999');
  const unknownKeyRes = await handleWorkerFetch(
    new Request(unknownKeyUrl),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(unknownKeyRes.status, 401);

  // 3. Wrong ad_unit (signed with wrong ad_unit by attacker/misconfig) -> 403
  const wrongAdUnitUrl = await buildSignedAdMobSsvUrl({
    privateKey: fixture.privateKey,
    keyId: fixture.keyId,
    adUnit: 'ca-app-pub-3940256099942544/5224354917',
    customData: session.customData,
    timestampSec: Math.floor(now / 1000),
    transactionId: 'admob_tx_wrong_unit_1',
  });
  const wrongUnitRes = await handleWorkerFetch(
    new Request(wrongAdUnitUrl),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(wrongUnitRes.status, 403);

  // 4. Stale timestamp (> 900s old) -> 400
  const staleUrl = await buildSignedAdMobSsvUrl({
    privateKey: fixture.privateKey,
    keyId: fixture.keyId,
    customData: session.customData,
    timestampSec: Math.floor((now - 1_200_000) / 1000),
    transactionId: 'admob_tx_stale_1',
  });
  const staleRes = await handleWorkerFetch(
    new Request(staleUrl),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(staleRes.status, 400);

  // 5. Theme target verification passes SSV and grants permanent unlock with 0 wallet credits
  const okThemeRes = await handleWorkerFetch(
    new Request(validUrl),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(okThemeRes.status, 200);
  const claimThemeRes = await handleWorkerFetch(
    new Request('https://support.pocketpdf.workers.dev/claimRewardAdSession', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${session.sessionToken}`,
      },
      body: JSON.stringify({ session_id: session.sessionId }),
    }),
    env,
    () => now,
    fixture.keyFetcher
  );
  assert.equal(claimThemeRes.status, 200);
  const claimThemeJson = await claimThemeRes.json();
  assert.equal(claimThemeJson.granted, true);
  assert.equal(claimThemeJson.targetId, 'THEME_NOCTURNE_GOUACHE');
  assert.equal(claimThemeJson.creditsGranted, 0);
});

test('AdMob SSV honors raw percent-encoded values and enforces parameter order, integer amounts, expiry, target match, and key-fetch cooldown', async () => {
  const { db } = createD1TestDatabase();
  const now = 1_750_000_000_000;
  let keyFetchCount = 0;
  const rawFixture = await createEcdsaKeyFixture('3335741209');
  const countingKeyFetcher = async (url) => {
    keyFetchCount += 1;
    return rawFixture.keyFetcher(url);
  };
  const env = baseEnv(db, {
    ADMOB_EXPECTED_AD_UNIT_ID: 'ca-app-pub-1921514214121911/2538461907',
    ADMOB_SSV_ALLOWED_MAX_AGE_SECONDS: '900',
  });

  const makeSession = async (targetId = 'UNIFIED_CREDITS', ip = '198.51.100.30', ts = now) => {
    const res = await handleWorkerFetch(
      new Request('https://support.pocketpdf.workers.dev/createRewardAdSession', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'CF-Connecting-IP': ip },
        body: JSON.stringify({ target_id: targetId }),
      }),
      env,
      () => ts,
      countingKeyFetcher
    );
    assert.equal(res.status, 200);
    return res.json();
  };

  // 1. Percent-encoded reward_item ('wallet credits' -> 'wallet%20credits') verifies against raw query bytes
  const encodedSession = await makeSession('UNIFIED_CREDITS', '198.51.100.31');
  const encodedUrl = await buildSignedAdMobSsvUrl({
    privateKey: rawFixture.privateKey,
    keyId: rawFixture.keyId,
    customData: encodedSession.customData,
    rewardItem: 'wallet credits',
    timestampSec: Math.floor(now / 1000),
    transactionId: 'admob_tx_encoded_1',
  });
  assert.ok(encodedUrl.includes('reward_item=wallet%20credits'));
  const encodedRes = await handleWorkerFetch(
    new Request(encodedUrl),
    env,
    () => now,
    countingKeyFetcher
  );
  assert.equal(encodedRes.status, 200);
  assert.equal((await encodedRes.json()).verified, true);
  assert.equal(keyFetchCount, 1);

  // 2. Extra trailing parameter after key_id rejected -> 400
  const extraParamRes = await handleWorkerFetch(
    new Request(`${encodedUrl}&extra=1`),
    env,
    () => now,
    countingKeyFetcher
  );
  assert.equal(extraParamRes.status, 400);

  // 3. Reordered key_id before signature rejected -> 400
  const reorderedUrl = encodedUrl.replace(
    /&signature=([^&]+)&key_id=([^&]+)$/,
    '&key_id=$2&signature=$1'
  );
  const reorderedRes = await handleWorkerFetch(
    new Request(reorderedUrl),
    env,
    () => now,
    countingKeyFetcher
  );
  assert.equal(reorderedRes.status, 400);

  // 4. Zero, negative, and fractional reward_amount values rejected -> 400
  for (const badAmount of ['0', '-5', '12.5']) {
    const badAmtSession = await makeSession('UNIFIED_CREDITS', '198.51.100.32');
    const badAmtUrl = await buildSignedAdMobSsvUrl({
      privateKey: rawFixture.privateKey,
      keyId: rawFixture.keyId,
      customData: badAmtSession.customData,
      rewardAmount: badAmount,
      timestampSec: Math.floor(now / 1000),
      transactionId: `admob_tx_bad_amt_${badAmount.replace(/[^a-z0-9]/gi, '_')}`,
    });
    const badAmtRes = await handleWorkerFetch(
      new Request(badAmtUrl),
      env,
      () => now,
      countingKeyFetcher
    );
    assert.equal(badAmtRes.status, 400);
  }

  // 5. Future timestamp (> 60s ahead) rejected -> 400
  const futureSession = await makeSession('UNIFIED_CREDITS', '198.51.100.33');
  const futureUrl = await buildSignedAdMobSsvUrl({
    privateKey: rawFixture.privateKey,
    keyId: rawFixture.keyId,
    customData: futureSession.customData,
    timestampSec: Math.floor((now + 120_000) / 1000),
    transactionId: 'admob_tx_future_1',
  });
  const futureRes = await handleWorkerFetch(
    new Request(futureUrl),
    env,
    () => now,
    countingKeyFetcher
  );
  assert.equal(futureRes.status, 400);

  // 6. Expired session rejected -> 410
  const expiredSession = await makeSession('UNIFIED_CREDITS', '198.51.100.34', now - 2 * 60 * 60 * 1000);
  const expiredUrl = await buildSignedAdMobSsvUrl({
    privateKey: rawFixture.privateKey,
    keyId: rawFixture.keyId,
    customData: expiredSession.customData,
    timestampSec: Math.floor(now / 1000),
    transactionId: 'admob_tx_expired_1',
  });
  const expiredRes = await handleWorkerFetch(
    new Request(expiredUrl),
    env,
    () => now,
    countingKeyFetcher
  );
  assert.equal(expiredRes.status, 410);

  // 7. Mismatched target_id in custom_data rejected -> 403
  const targetSession = await makeSession('UNIFIED_CREDITS', '198.51.100.35');
  const mismatchedUrl = await buildSignedAdMobSsvUrl({
    privateKey: rawFixture.privateKey,
    keyId: rawFixture.keyId,
    customData: `pocketpdf.THEME_NOCTURNE_GOUACHE.${targetSession.sessionNonce}`,
    timestampSec: Math.floor(now / 1000),
    transactionId: 'admob_tx_target_mismatch_1',
  });
  const mismatchedRes = await handleWorkerFetch(
    new Request(mismatchedUrl),
    env,
    () => now,
    countingKeyFetcher
  );
  assert.equal(mismatchedRes.status, 403);

  // 8. Unknown key_id burst within cooldown does NOT trigger repeated remote key fetches
  const fetchesBefore = keyFetchCount;
  for (let i = 0; i < 3; i += 1) {
    const unknownRes = await handleWorkerFetch(
      new Request(encodedUrl.replace(`key_id=${rawFixture.keyId}`, `key_id=888888000${i}`)),
      env,
      () => now,
      countingKeyFetcher
    );
    assert.equal(unknownRes.status, 401);
  }
  assert.equal(keyFetchCount, fetchesBefore);
});
