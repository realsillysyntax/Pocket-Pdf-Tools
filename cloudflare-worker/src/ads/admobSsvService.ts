import {
  bytesToHex,
  generateSessionToken,
  isValidSupportId,
  sha256Hex,
  timingSafeEqualHex,
} from '../providers/supportkori.js';
import { D1DatabaseLike, D1SupportTransactionStore } from '../storage/d1Store.js';
import { ServiceHttpResponse } from '../supportService.js';

export const DEFAULT_ADMOB_VERIFIER_KEYS_URL = 'https://www.gstatic.com/admob/reward/verifier-keys.json';
const ALLOWED_VERIFIER_KEY_HOSTS = new Set(['www.gstatic.com', 'gstatic.com']);
const MAX_VERIFIER_KEYS_BYTES = 128 * 1024;
const SESSION_TTL_MS = 60 * 60 * 1000; // 1 hour
const VERIFIER_KEYS_CACHE_TTL_MS = 12 * 60 * 60 * 1000; // 12 hours
const VERIFIER_KEYS_REFRESH_COOLDOWN_MS = 60 * 1000;
const DEFAULT_CREDITS_PER_AD = 50;

const TARGET_ID_REGEX = /^[A-Z0-9_]{2,64}$/;
const AD_UNIT_ID_REGEX = /^ca-app-pub-\d{16}\/\d{10}$/;

export interface AdMobVerifierKey {
  keyId: string;
  pem: string;
  base64: string;
}

export type VerifierKeyFetcher = (url: string) => Promise<AdMobVerifierKey[]>;

export interface AdMobSsvConfig {
  expectedAdUnitId: string;
  verifierKeysUrl: string;
  allowedMaxAgeSeconds: number;
  creditsPerRewardedAd?: number;
}

interface RewardAdSessionRow {
  session_id: string;
  session_nonce: string;
  session_token_hash: string;
  ad_unit_id: string;
  target_id: string;
  credits_amount: number;
  status: string;
  ssv_transaction_id: string | null;
  reward_item: string | null;
  reward_amount: number | null;
  ssv_verified_at_ms: number | null;
  claimed_at_ms: number | null;
  created_at_ms: number;
  expires_at_ms: number;
  updated_at_ms: number;
}

interface CachedVerifierKeyRow {
  key_id: string;
  pem: string;
  base64_spki: string;
  fetched_at_ms: number;
  expires_at_ms: number;
}

const textEncoder = new TextEncoder();

function generateRewardSessionId(): string {
  const bytes = new Uint8Array(12);
  crypto.getRandomValues(bytes);
  return `rew_${bytesToHex(bytes)}`;
}

function generateRewardNonce(): string {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return bytesToHex(bytes);
}

function decodeBase64UrlToBytes(input: string): Uint8Array | null {
  const trimmed = String(input ?? '').replace(/\s+/g, '');
  if (!trimmed || !/^[A-Za-z0-9+/_-]+={0,2}$/.test(trimmed)) {
    return null;
  }
  const std = trimmed.replace(/-/g, '+').replace(/_/g, '/');
  const padLen = (4 - (std.length % 4)) % 4;
  const padded = std + '='.repeat(padLen);
  try {
    const bin = atob(padded);
    const out = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i += 1) {
      out[i] = bin.charCodeAt(i);
    }
    return out;
  } catch {
    return null;
  }
}

function extractSpkiBytesFromKey(key: AdMobVerifierKey): Uint8Array | null {
  if (key.base64 && key.base64.trim()) {
    const decoded = decodeBase64UrlToBytes(key.base64.trim());
    if (decoded && decoded.byteLength > 0) return decoded;
  }
  if (key.pem && key.pem.trim()) {
    const stripped = key.pem
      .replace(/-----BEGIN PUBLIC KEY-----/g, '')
      .replace(/-----END PUBLIC KEY-----/g, '')
      .replace(/\s+/g, '');
    return decodeBase64UrlToBytes(stripped);
  }
  return null;
}

/**
 * Converts an ASN.1 DER ECDSA P-256 signature (`SEQUENCE { INTEGER r, INTEGER s }`)
 * into the 64-byte IEEE P1363 `(r || s)` format required by Web Crypto ECDSA P-256.
 * Rejects malformed encodings cleanly without throwing.
 */
export function normalizeEcdsaSignatureToP1363(rawSig: Uint8Array): Uint8Array | null {
  if (rawSig.byteLength === 64) {
    return rawSig;
  }
  if (rawSig.byteLength < 8 || rawSig[0] !== 0x30) {
    return null;
  }
  let offset = 1;
  let seqLen = rawSig[offset++];
  if ((seqLen & 0x80) !== 0) {
    const lenBytes = seqLen & 0x7f;
    if (lenBytes !== 1 || offset >= rawSig.byteLength) return null;
    seqLen = rawSig[offset++];
  }
  if (offset + seqLen !== rawSig.byteLength) {
    return null;
  }

  const readCoord = (): Uint8Array | null => {
    if (offset + 2 > rawSig.byteLength || rawSig[offset] !== 0x02) return null;
    offset += 1;
    const len = rawSig[offset++];
    if (len <= 0 || offset + len > rawSig.byteLength) return null;
    let slice = rawSig.slice(offset, offset + len);
    offset += len;
    while (slice.length > 32 && slice[0] === 0x00) {
      slice = slice.slice(1);
    }
    if (slice.length > 32) return null;
    const padded = new Uint8Array(32);
    padded.set(slice, 32 - slice.length);
    return padded;
  };

  const r = readCoord();
  const s = readCoord();
  if (!r || !s || offset !== rawSig.byteLength) {
    return null;
  }

  const out = new Uint8Array(64);
  out.set(r, 0);
  out.set(s, 32);
  return out;
}

/**
 * Extracts Google AdMob SSV signed query prefix up to `&signature=` using the exact raw
 * query string received on the wire (per Google AdMob SSV / Tink RewardedAdsVerifier docs),
 * and enforces strictly one trailing `&signature=...&key_id=...` pair with no extra params.
 */
export function buildAdMobSignedContent(rawUrl: URL): { ok: true; messageBytes: Uint8Array } | { ok: false; reason: string } {
  const rawQuery = rawUrl.search.startsWith('?') ? rawUrl.search.slice(1) : rawUrl.search;
  if (!rawQuery) {
    return { ok: false, reason: 'Missing SSV query parameters.' };
  }
  const sigCount = rawUrl.searchParams.getAll('signature').length;
  const keyIdCount = rawUrl.searchParams.getAll('key_id').length;
  if (sigCount !== 1 || keyIdCount !== 1) {
    return { ok: false, reason: 'Missing or duplicate signature / key_id query parameters.' };
  }

  const sigIndex = rawQuery.indexOf('&signature=');
  if (sigIndex <= 0) {
    return { ok: false, reason: 'SSV query string is missing trailing signature parameter.' };
  }
  const rawTrailing = rawQuery.slice(sigIndex + 1);
  if (!/^signature=[^&]+&key_id=[^&]+$/.test(rawTrailing)) {
    return { ok: false, reason: 'SSV signature and key_id must be the final two query parameters in order.' };
  }

  const rawPrefix = rawQuery.slice(0, sigIndex);
  const parts = rawPrefix.split('&');
  for (const part of parts) {
    const eq = part.indexOf('=');
    if (eq <= 0) {
      return { ok: false, reason: 'Malformed query segment in SSV callback.' };
    }
    const key = part.slice(0, eq);
    if (key === 'signature' || key === 'key_id') {
      return { ok: false, reason: 'Unexpected signature/key_id placement in signed prefix.' };
    }
  }

  return { ok: true, messageBytes: textEncoder.encode(rawPrefix) };
}

export function parseCustomDataBinding(
  customData: string
): { targetId: string; sessionNonce: string } | null {
  const trimmed = String(customData ?? '').trim();
  const sep = trimmed.includes('.') ? '.' : trimmed.includes(':') ? ':' : null;
  if (!sep) return null;
  const parts = trimmed.split(sep);
  if (parts.length !== 3 || parts[0] !== 'pocketpdf') return null;
  const targetId = parts[1]?.trim() ?? '';
  const sessionNonce = parts[2]?.trim() ?? '';
  if (!TARGET_ID_REGEX.test(targetId) || !isValidSupportId(sessionNonce) || sessionNonce.length < 16) {
    return null;
  }
  return { targetId, sessionNonce };
}

export async function fetchGoogleAdMobVerifierKeys(urlString: string): Promise<AdMobVerifierKey[]> {
  let parsed: URL;
  try {
    parsed = new URL(urlString);
  } catch {
    throw new Error('Invalid verifier keys URL.');
  }
  if (parsed.protocol !== 'https:') {
    throw new Error('AdMob verifier keys URL must use HTTPS.');
  }
  if (parsed.username || parsed.password || !ALLOWED_VERIFIER_KEY_HOSTS.has(parsed.hostname.toLowerCase())) {
    throw new Error('AdMob verifier keys URL host is not allowlisted.');
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 8000);
  try {
    const response = await fetch(parsed.toString(), {
      method: 'GET',
      headers: { Accept: 'application/json' },
      redirect: 'error',
      signal: controller.signal,
    });
    if (!response.ok) {
      throw new Error(`Verifier keys endpoint returned HTTP ${response.status}`);
    }
    const contentLenHeader = response.headers.get('Content-Length');
    if (contentLenHeader) {
      const contentLen = Number(contentLenHeader);
      if (Number.isFinite(contentLen) && contentLen > MAX_VERIFIER_KEYS_BYTES) {
        throw new Error('Verifier keys response exceeds allowed size.');
      }
    }
    const rawText = await response.text();
    if (rawText.length > MAX_VERIFIER_KEYS_BYTES) {
      throw new Error('Verifier keys response exceeds allowed size.');
    }
    const json = JSON.parse(rawText) as { keys?: unknown[] };
    if (!json || !Array.isArray(json.keys)) {
      throw new Error('Malformed verifier keys response.');
    }
    const out: AdMobVerifierKey[] = [];
    for (const entry of json.keys) {
      if (!entry || typeof entry !== 'object') continue;
      const obj = entry as Record<string, unknown>;
      const keyIdRaw = obj.keyId;
      const keyId =
        typeof keyIdRaw === 'number' || typeof keyIdRaw === 'string'
          ? String(keyIdRaw).trim()
          : '';
      const pem = typeof obj.pem === 'string' ? obj.pem.trim() : '';
      const base64 = typeof obj.base64 === 'string' ? obj.base64.trim() : '';
      if (keyId && (base64 || pem)) {
        out.push({ keyId, pem, base64 });
      }
    }
    return out;
  } finally {
    clearTimeout(timer);
  }
}

export class AdMobSsvService {
  constructor(
    private readonly db: D1DatabaseLike,
    private readonly rateLimiter: D1SupportTransactionStore,
    private readonly config: AdMobSsvConfig,
    private readonly keyFetcher: VerifierKeyFetcher = fetchGoogleAdMobVerifierKeys,
    private readonly nowFn: () => number = () => Date.now()
  ) {}

  private async resolveVerifierKey(keyId: string): Promise<AdMobVerifierKey | null> {
    const now = this.nowFn();
    const cached = await this.db
      .prepare(
        `SELECT key_id, pem, base64_spki, fetched_at_ms, expires_at_ms
         FROM admob_verifier_keys_cache
         WHERE key_id = ?1`
      )
      .bind(keyId)
      .first<CachedVerifierKeyRow>();

    if (cached && cached.expires_at_ms > now) {
      return {
        keyId: cached.key_id,
        pem: cached.pem,
        base64: cached.base64_spki,
      };
    }

    const refreshGate = await this.rateLimiter.checkAndConsume(
      'admob_verifier_keys_refresh',
      1,
      VERIFIER_KEYS_REFRESH_COOLDOWN_MS
    );
    if (!refreshGate.allowed) {
      if (cached) {
        return {
          keyId: cached.key_id,
          pem: cached.pem,
          base64: cached.base64_spki,
        };
      }
      return null;
    }

    const keys = await this.keyFetcher(this.config.verifierKeysUrl);
    if (keys.length > 0) {
      const expiresAt = now + VERIFIER_KEYS_CACHE_TTL_MS;
      const statements = keys.slice(0, 32).map((k) =>
        this.db
          .prepare(
            `INSERT INTO admob_verifier_keys_cache (key_id, pem, base64_spki, fetched_at_ms, expires_at_ms)
             VALUES (?1, ?2, ?3, ?4, ?5)
             ON CONFLICT(key_id) DO UPDATE SET
               pem = excluded.pem,
               base64_spki = excluded.base64_spki,
               fetched_at_ms = excluded.fetched_at_ms,
               expires_at_ms = excluded.expires_at_ms`
          )
          .bind(k.keyId, k.pem, k.base64, now, expiresAt)
      );
      await this.db.batch(statements);
    }

    return keys.find((k) => k.keyId === keyId) ?? null;
  }

  private async verifyEcdsaSha256Signature(
    messageBytes: Uint8Array,
    signatureParam: string,
    key: AdMobVerifierKey
  ): Promise<boolean> {
    const rawSig = decodeBase64UrlToBytes(signatureParam);
    if (!rawSig) return false;
    const p1363Sig = normalizeEcdsaSignatureToP1363(rawSig);
    if (!p1363Sig) return false;

    const spkiBytes = extractSpkiBytesFromKey(key);
    if (!spkiBytes) return false;

    try {
      const spkiBuffer = spkiBytes.buffer.slice(
        spkiBytes.byteOffset,
        spkiBytes.byteOffset + spkiBytes.byteLength
      ) as ArrayBuffer;
      const cryptoKey = await crypto.subtle.importKey(
        'spki',
        spkiBuffer,
        { name: 'ECDSA', namedCurve: 'P-256' },
        false,
        ['verify']
      );
      const sigBuffer = p1363Sig.buffer.slice(
        p1363Sig.byteOffset,
        p1363Sig.byteOffset + p1363Sig.byteLength
      ) as ArrayBuffer;
      const msgBuffer = messageBytes.buffer.slice(
        messageBytes.byteOffset,
        messageBytes.byteOffset + messageBytes.byteLength
      ) as ArrayBuffer;
      return await crypto.subtle.verify(
        { name: 'ECDSA', hash: 'SHA-256' },
        cryptoKey,
        sigBuffer,
        msgBuffer
      );
    } catch {
      return false;
    }
  }

  async createRewardSession(params: {
    callerKey: string;
    targetId?: string;
    adUnitId?: string;
  }): Promise<ServiceHttpResponse> {
    const rate = await this.rateLimiter.checkAndConsume(
      `reward_create_${params.callerKey || 'anon'}`,
      30,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: { ok: false, error: 'Too many reward session requests.' },
      };
    }

    const expectedAdUnit = this.config.expectedAdUnitId.trim();
    if (!AD_UNIT_ID_REGEX.test(expectedAdUnit)) {
      return {
        statusCode: 500,
        body: { ok: false, error: 'Server AdMob expected ad unit is not configured.' },
      };
    }

    const requestedAdUnit = (params.adUnitId ?? expectedAdUnit).trim();
    if (requestedAdUnit !== expectedAdUnit) {
      return {
        statusCode: 403,
        body: { ok: false, error: 'Ad unit ID mismatch for production SSV session.' },
      };
    }

    const cleanTargetId = (params.targetId ?? 'UNIFIED_CREDITS').trim().toUpperCase();
    if (!TARGET_ID_REGEX.test(cleanTargetId)) {
      return {
        statusCode: 400,
        body: { ok: false, error: 'Invalid reward target_id.' },
      };
    }

    const now = this.nowFn();
    const sessionId = generateRewardSessionId();
    const sessionNonce = generateRewardNonce();
    const sessionToken = generateSessionToken();
    const sessionTokenHash = await sha256Hex(sessionToken);
    const expiresAtMs = now + SESSION_TTL_MS;
    const creditsAmount = this.config.creditsPerRewardedAd ?? DEFAULT_CREDITS_PER_AD;

    await this.db
      .prepare(
        `INSERT INTO reward_ad_sessions (
          session_id, session_nonce, session_token_hash, ad_unit_id, target_id,
          credits_amount, status, created_at_ms, expires_at_ms, updated_at_ms
        ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, 'pending', ?7, ?8, ?7)`
      )
      .bind(
        sessionId,
        sessionNonce,
        sessionTokenHash,
        expectedAdUnit,
        cleanTargetId,
        creditsAmount,
        now,
        expiresAtMs
      )
      .run();

    return {
      statusCode: 200,
      body: {
        ok: true,
        sessionId,
        sessionNonce,
        sessionToken,
        customData: `pocketpdf.${cleanTargetId}.${sessionNonce}`,
        expiresAtMs,
      },
    };
  }

  async handleSsvCallback(params: {
    url: URL;
    callerKey: string;
  }): Promise<ServiceHttpResponse> {
    const rate = await this.rateLimiter.checkAndConsume(
      `admob_ssv_${params.callerKey || 'google'}`,
      240,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: { accepted: false, error: 'Too many SSV callback requests.' },
      };
    }

    const expectedAdUnit = this.config.expectedAdUnitId.trim();
    if (!AD_UNIT_ID_REGEX.test(expectedAdUnit)) {
      return {
        statusCode: 500,
        body: { accepted: false, error: 'Expected AdMob Ad Unit ID is not configured.' },
      };
    }

    const signed = buildAdMobSignedContent(params.url);
    if (!signed.ok) {
      return {
        statusCode: 400,
        body: { accepted: false, error: signed.reason },
      };
    }

    const signature = params.url.searchParams.get('signature') ?? '';
    const keyId = (params.url.searchParams.get('key_id') ?? '').trim();
    const transactionId = (params.url.searchParams.get('transaction_id') ?? '').trim();
    const adUnit = (params.url.searchParams.get('ad_unit') ?? '').trim();
    const customData = params.url.searchParams.get('custom_data') ?? '';
    const rewardItem = (params.url.searchParams.get('reward_item') ?? '').trim().slice(0, 64);
    const rewardAmountRaw = Number(params.url.searchParams.get('reward_amount') ?? '0');
    const timestampRaw = Number(params.url.searchParams.get('timestamp') ?? 'NaN');

    if (!keyId || !/^\d{1,24}$/.test(keyId)) {
      return { statusCode: 400, body: { accepted: false, error: 'Invalid SSV key_id.' } };
    }
    if (!transactionId || transactionId.length > 128 || !/^[a-zA-Z0-9._:-]+$/.test(transactionId)) {
      return { statusCode: 400, body: { accepted: false, error: 'Invalid SSV transaction_id.' } };
    }

    let key: AdMobVerifierKey | null;
    try {
      key = await this.resolveVerifierKey(keyId);
    } catch {
      return {
        statusCode: 503,
        body: { accepted: false, error: 'Unable to fetch AdMob SSV verifier keys.' },
      };
    }
    if (!key) {
      return {
        statusCode: 401,
        body: { accepted: false, error: 'Unknown AdMob SSV key_id.' },
      };
    }

    const sigValid = await this.verifyEcdsaSha256Signature(signed.messageBytes, signature, key);
    if (!sigValid) {
      return {
        statusCode: 401,
        body: { accepted: false, error: 'Invalid AdMob SSV ECDSA signature.' },
      };
    }

    // Signature is cryptographically valid; now verify claims and anti-replay invariants.
    if (adUnit !== expectedAdUnit) {
      return {
        statusCode: 403,
        body: { accepted: false, error: 'Ad unit does not match production unit.' },
      };
    }

    if (!Number.isSafeInteger(rewardAmountRaw) || rewardAmountRaw <= 0) {
      return {
        statusCode: 400,
        body: { accepted: false, error: 'SSV reward_amount must be a positive integer.' },
      };
    }
    const rewardAmount = rewardAmountRaw;

    const now = this.nowFn();
    const timestampMs = Number.isFinite(timestampRaw)
      ? timestampRaw < 1e12
        ? timestampRaw * 1000
        : timestampRaw
      : NaN;
    const maxAgeMs = Math.max(60, this.config.allowedMaxAgeSeconds) * 1000;
    if (!Number.isFinite(timestampMs) || now - timestampMs > maxAgeMs || timestampMs - now > 60_000) {
      return {
        statusCode: 400,
        body: { accepted: false, error: 'SSV callback timestamp outside allowed window.' },
      };
    }

    const binding = parseCustomDataBinding(customData);
    if (!binding) {
      return {
        statusCode: 400,
        body: { accepted: false, error: 'Invalid SSV custom_data session binding.' },
      };
    }

    const session = await this.db
      .prepare(
        `SELECT session_id, session_nonce, ad_unit_id, target_id, status, ssv_transaction_id, expires_at_ms
         FROM reward_ad_sessions
         WHERE session_nonce = ?1`
      )
      .bind(binding.sessionNonce)
      .first<Pick<RewardAdSessionRow, 'session_id' | 'session_nonce' | 'ad_unit_id' | 'target_id' | 'status' | 'ssv_transaction_id' | 'expires_at_ms'>>();

    if (!session) {
      return {
        statusCode: 404,
        body: { accepted: false, error: 'Reward session not found for SSV custom_data.' },
      };
    }
    if (session.ad_unit_id !== adUnit) {
      return {
        statusCode: 403,
        body: { accepted: false, error: 'Ad unit mismatch for reward session.' },
      };
    }
    if (session.target_id !== binding.targetId) {
      return {
        statusCode: 403,
        body: { accepted: false, error: 'Reward target mismatch for session.' },
      };
    }
    if (session.expires_at_ms <= now) {
      return {
        statusCode: 410,
        body: { accepted: false, error: 'Reward session has expired.' },
      };
    }

    const existingEvent = await this.db
      .prepare('SELECT transaction_id FROM admob_ssv_events WHERE transaction_id = ?1')
      .bind(transactionId)
      .first<{ transaction_id: string }>();
    if (existingEvent) {
      return {
        statusCode: 200,
        body: {
          accepted: true,
          duplicate: true,
          transactionId,
          sessionId: session.session_id,
        },
      };
    }

    if (session.status !== 'pending') {
      return {
        statusCode: 409,
        body: {
          accepted: false,
          error: 'Reward session already verified or claimed with another transaction.',
        },
      };
    }

    let insertResChanges = 0;
    try {
      const insertRes = await this.db
        .prepare(
          `INSERT OR IGNORE INTO admob_ssv_events (
            transaction_id, session_nonce, ad_unit, key_id,
            reward_item, reward_amount, timestamp_ms, verified_at_ms
          ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)`
        )
        .bind(
          transactionId,
          binding.sessionNonce,
          adUnit,
          keyId,
          rewardItem || null,
          rewardAmount,
          timestampMs,
          now
        )
        .run();
      insertResChanges = insertRes.meta?.changes ?? 0;
    } catch {
      insertResChanges = 0;
    }

    if (insertResChanges === 0) {
      return {
        statusCode: 200,
        body: {
          accepted: true,
          duplicate: true,
          transactionId,
          sessionId: session.session_id,
        },
      };
    }

    const updateRes = await this.db
      .prepare(
        `UPDATE reward_ad_sessions
         SET status = 'ssv_verified',
             ssv_transaction_id = ?1,
             reward_item = ?2,
             reward_amount = ?3,
             ssv_verified_at_ms = ?4,
             updated_at_ms = ?4
         WHERE session_id = ?5 AND status = 'pending' AND expires_at_ms > ?4`
      )
      .bind(transactionId, rewardItem || null, rewardAmount, now, session.session_id)
      .run();

    if ((updateRes.meta?.changes ?? 0) === 0) {
      return {
        statusCode: 409,
        body: { accepted: false, error: 'Unable to bind SSV event to reward session.' },
      };
    }

    return {
      statusCode: 200,
      body: {
        accepted: true,
        duplicate: false,
        verified: true,
        transactionId,
        sessionId: session.session_id,
      },
    };
  }

  private async authenticateSession(params: {
    sessionId: string;
    presentedToken: string | null;
  }): Promise<{ ok: true; session: RewardAdSessionRow } | { ok: false; response: ServiceHttpResponse }> {
    if (!params.presentedToken) {
      return {
        ok: false,
        response: {
          statusCode: 401,
          body: {
            granted: false,
            verified: false,
            error: 'Session capability token required (Authorization: Bearer <sessionToken>).',
          },
        },
      };
    }

    const cleanId = String(params.sessionId ?? '').trim();
    if (!isValidSupportId(cleanId)) {
      return {
        ok: false,
        response: {
          statusCode: 400,
          body: { granted: false, verified: false, error: 'Invalid reward session identifier.' },
        },
      };
    }

    const session = await this.db
      .prepare(
        `SELECT session_id, session_nonce, session_token_hash, ad_unit_id, target_id,
                credits_amount, status, ssv_transaction_id, reward_item, reward_amount,
                ssv_verified_at_ms, claimed_at_ms, created_at_ms, expires_at_ms, updated_at_ms
         FROM reward_ad_sessions
         WHERE session_id = ?1`
      )
      .bind(cleanId)
      .first<RewardAdSessionRow>();

    if (!session) {
      return {
        ok: false,
        response: {
          statusCode: 404,
          body: { granted: false, verified: false, error: 'Reward session not found.' },
        },
      };
    }

    const presentedHash = await sha256Hex(params.presentedToken);
    if (!timingSafeEqualHex(presentedHash, session.session_token_hash)) {
      return {
        ok: false,
        response: {
          statusCode: 403,
          body: { granted: false, verified: false, error: 'Forbidden: reward session token mismatch.' },
        },
      };
    }

    return { ok: true, session };
  }

  async getRewardSsvStatus(params: {
    callerKey: string;
    sessionId: string;
    presentedToken: string | null;
  }): Promise<ServiceHttpResponse> {
    const rate = await this.rateLimiter.checkAndConsume(
      `reward_status_${params.callerKey || 'anon'}`,
      60,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: { verified: false, error: 'Rate limit exceeded.' },
      };
    }

    const auth = await this.authenticateSession(params);
    if (!auth.ok) return auth.response;
    const s = auth.session;

    return {
      statusCode: 200,
      body: {
        verified: s.status === 'ssv_verified' || s.status === 'claimed',
        claimed: s.status === 'claimed',
        status: s.status,
        sessionId: s.session_id,
        targetId: s.target_id,
        ssvTransactionId: s.ssv_transaction_id,
        rewardAmount: s.reward_amount,
        expiresAtMs: s.expires_at_ms,
      },
    };
  }

  async claimRewardSession(params: {
    callerKey: string;
    sessionId: string;
    presentedToken: string | null;
  }): Promise<ServiceHttpResponse> {
    const rate = await this.rateLimiter.checkAndConsume(
      `reward_claim_${params.callerKey || 'anon'}`,
      30,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: { granted: false, error: 'Rate limit exceeded.' },
      };
    }

    const auth = await this.authenticateSession(params);
    if (!auth.ok) return auth.response;
    const s = auth.session;
    const now = this.nowFn();

    if (s.status === 'claimed') {
      return {
        statusCode: 409,
        body: {
          granted: false,
          status: 'already_claimed',
          error: 'Reward has already been claimed for this session.',
        },
      };
    }

    if (s.expires_at_ms <= now && s.status !== 'ssv_verified') {
      return {
        statusCode: 410,
        body: {
          granted: false,
          status: 'expired',
          error: 'Reward session expired without AdMob server verification.',
        },
      };
    }

    if (s.status !== 'ssv_verified' || !s.ssv_transaction_id) {
      return {
        statusCode: 202,
        body: {
          granted: false,
          status: 'pending',
          error: 'Awaiting Google AdMob server-side verification.',
        },
      };
    }

    const claimUpdate = await this.db
      .prepare(
        `UPDATE reward_ad_sessions
         SET status = 'claimed',
             claimed_at_ms = ?1,
             updated_at_ms = ?1
         WHERE session_id = ?2 AND status = 'ssv_verified'`
      )
      .bind(now, s.session_id)
      .run();

    if ((claimUpdate.meta?.changes ?? 0) === 0) {
      return {
        statusCode: 409,
        body: {
          granted: false,
          status: 'already_claimed',
          error: 'Reward has already been claimed.',
        },
      };
    }

    return {
      statusCode: 200,
      body: {
        granted: true,
        status: 'claimed',
        sessionId: s.session_id,
        transactionId: s.ssv_transaction_id,
        targetId: s.target_id,
        creditsGranted: s.target_id.startsWith('THEME_') ? 0 : s.credits_amount,
        claimedAtMs: now,
      },
    };
  }
}
