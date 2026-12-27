import {
  DonationProviderBackendAdapter,
  JsonValueType,
  NormalizedWebhookEvent,
  PathTypeInfo,
  ProviderWebhookConfig,
  ProviderVerificationCheckResult,
  SupportTransactionStatus,
  VerificationApiClient,
  WebhookHttpRequestData,
  WebhookStructureDiagnostics,
} from './types.js';

const VALID_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;
const textEncoder = new TextEncoder();
const textDecoder = new TextDecoder('utf-8');

export function isValidSupportId(value: string | undefined | null): value is string {
  return typeof value === 'string' && VALID_ID_REGEX.test(value);
}

export function resolveHeader(
  headers: Record<string, string | undefined>,
  targetName: string
): string {
  const needle = targetName.toLowerCase();
  for (const [key, value] of Object.entries(headers || {})) {
    if (key.toLowerCase() === needle && typeof value === 'string') {
      return value.trim();
    }
  }
  return '';
}

export function normalizeHexSignature(headerValue: string): string {
  const trimmed = String(headerValue ?? '').trim();
  if (!trimmed) return '';
  const lower = trimmed.toLowerCase();
  return lower.startsWith('sha256=') ? lower.slice('sha256='.length) : lower;
}

export function hexToBytes(hex: string): Uint8Array | null {
  if (!hex || hex.length % 2 !== 0 || !/^[0-9a-f]+$/i.test(hex)) {
    return null;
  }
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i += 1) {
    out[i] = Number.parseInt(hex.slice(i * 2, i * 2 + 2), 16);
  }
  return out;
}

export function bytesToHex(bytes: Uint8Array): string {
  let out = '';
  for (let i = 0; i < bytes.length; i += 1) {
    out += bytes[i].toString(16).padStart(2, '0');
  }
  return out;
}

export function timingSafeEqualBytes(a: Uint8Array, b: Uint8Array): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i += 1) {
    diff |= a[i] ^ b[i];
  }
  return diff === 0;
}

export function timingSafeEqualHex(aHex: string, bHex: string): boolean {
  const aBytes = hexToBytes(aHex.trim().toLowerCase());
  const bBytes = hexToBytes(bHex.trim().toLowerCase());
  if (!aBytes || !bBytes) return false;
  return timingSafeEqualBytes(aBytes, bBytes);
}

export async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', textEncoder.encode(value));
  return bytesToHex(new Uint8Array(digest));
}

export function generateSessionToken(): string {
  const bytes = new Uint8Array(32);
  crypto.getRandomValues(bytes);
  return bytesToHex(bytes);
}

export function generateSessionId(): string {
  const bytes = new Uint8Array(12);
  crypto.getRandomValues(bytes);
  return `sup_${bytesToHex(bytes)}`;
}

export async function computeHmacSha256Hex(
  rawBody: Uint8Array | string,
  secret: string
): Promise<string> {
  const bodyBytes = typeof rawBody === 'string' ? textEncoder.encode(rawBody) : rawBody;
  const key = await crypto.subtle.importKey(
    'raw',
    textEncoder.encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign']
  );
  const sig = await crypto.subtle.sign('HMAC', key, bodyBytes);
  return bytesToHex(new Uint8Array(sig));
}

export async function verifyHmacSha256Signature(
  rawBody: Uint8Array,
  signatureHeader: string,
  webhookSecret: string
): Promise<boolean> {
  const providedHex = normalizeHexSignature(signatureHeader);
  const providedBytes = hexToBytes(providedHex);
  if (!providedBytes) {
    return false;
  }
  const expectedHex = await computeHmacSha256Hex(rawBody, webhookSecret);
  const expectedBytes = hexToBytes(expectedHex);
  if (!expectedBytes) {
    return false;
  }
  return timingSafeEqualBytes(providedBytes, expectedBytes);
}

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' && !Array.isArray(value)
    ? (value as Record<string, unknown>)
    : {};
}

function firstNonEmptyString(...values: unknown[]): string {
  for (const v of values) {
    if (typeof v === 'string' && v.trim()) {
      return v.trim();
    }
  }
  return '';
}

const CREATOR_CANDIDATE_PATHS: ReadonlyArray<readonly [string, readonly string[]]> = [
  ['root.creator', ['creator']],
  ['root.creator.slug', ['creator', 'slug']],
  ['root.creator.username', ['creator', 'username']],
  ['root.creator.id', ['creator', 'id']],
  ['root.creator_slug', ['creator_slug']],
  ['root.creator_username', ['creator_username']],
  ['root.creator_id', ['creator_id']],
  ['root.creatorSlug', ['creatorSlug']],
  ['root.pageSlug', ['pageSlug']],
  ['root.recipient.slug', ['recipient', 'slug']],
  ['root.page.slug', ['page', 'slug']],
  ['data.creator', ['data', 'creator']],
  ['data.creator.slug', ['data', 'creator', 'slug']],
  ['data.creator.username', ['data', 'creator', 'username']],
  ['data.creator.id', ['data', 'creator', 'id']],
  ['data.creator_slug', ['data', 'creator_slug']],
  ['data.creator_username', ['data', 'creator_username']],
  ['data.creator_id', ['data', 'creator_id']],
  ['data.creatorSlug', ['data', 'creatorSlug']],
  ['data.pageSlug', ['data', 'pageSlug']],
  ['data.recipient.slug', ['data', 'recipient', 'slug']],
  ['data.page.slug', ['data', 'page', 'slug']],
  ['data.metadata', ['data', 'metadata']],
];

const SESSION_CANDIDATE_PATHS: ReadonlyArray<readonly [string, readonly string[]]> = [
  ['root.client_session', ['client_session']],
  ['root.session_id', ['session_id']],
  ['root.metadata.client_session', ['metadata', 'client_session']],
  ['root.metadata.session_id', ['metadata', 'session_id']],
  ['data.client_session', ['data', 'client_session']],
  ['data.session_id', ['data', 'session_id']],
  ['data.metadata.client_session', ['data', 'metadata', 'client_session']],
  ['data.metadata.session_id', ['data', 'metadata', 'session_id']],
];

function classifyJsonValueType(value: unknown): JsonValueType {
  if (value === null) return 'null';
  if (Array.isArray(value)) return 'array';
  switch (typeof value) {
    case 'string':
      return 'string';
    case 'number':
      return 'number';
    case 'boolean':
      return 'boolean';
    case 'object':
      return 'object';
    default:
      return 'absent';
  }
}

function readOwnPathInfo(root: Record<string, unknown>, segments: readonly string[]): PathTypeInfo {
  let current: unknown = root;
  for (const segment of segments) {
    if (!current || typeof current !== 'object' || Array.isArray(current)) {
      return { exists: false, type: 'absent' };
    }
    const record = current as Record<string, unknown>;
    if (!Object.prototype.hasOwnProperty.call(record, segment)) {
      return { exists: false, type: 'absent' };
    }
    current = record[segment];
  }
  if (current === undefined) {
    return { exists: false, type: 'absent' };
  }
  return { exists: true, type: classifyJsonValueType(current) };
}

export function inspectWebhookStructure(
  root: Record<string, unknown>,
  hasSessionReference: boolean
): WebhookStructureDiagnostics {
  const creatorPaths: Record<string, PathTypeInfo> = {};
  for (const [label, segments] of CREATOR_CANDIDATE_PATHS) {
    creatorPaths[label] = readOwnPathInfo(root, segments);
  }

  const sessionPaths: Record<string, PathTypeInfo> = {};
  for (const [label, segments] of SESSION_CANDIDATE_PATHS) {
    sessionPaths[label] = readOwnPathInfo(root, segments);
  }

  return {
    creatorPaths,
    sessionPaths,
    hasSessionReference,
  };
}

function parseTimestampMs(raw: unknown): number | undefined {
  if (typeof raw === 'number' && Number.isFinite(raw)) {
    return raw < 1e12 ? raw * 1000 : raw;
  }
  if (typeof raw === 'string' && raw.trim()) {
    const asNum = Number(raw.trim());
    if (Number.isFinite(asNum)) {
      return asNum < 1e12 ? asNum * 1000 : asNum;
    }
    const parsed = Date.parse(raw.trim());
    if (Number.isFinite(parsed)) {
      return parsed;
    }
  }
  return undefined;
}

function normalizeStatus(rawStatus: string): SupportTransactionStatus {
  const lower = rawStatus.trim().toLowerCase();
  switch (lower) {
    case 'cancelled':
    case 'canceled':
    case 'aborted':
      return 'cancelled';
    case 'failed':
    case 'failure':
    case 'declined':
    case 'error':
      return 'failed';
    case 'pending':
    case 'processing':
    case 'initiated':
      return 'pending';
    case 'verification_required':
    case 'requires_verification':
    case 'review':
      return 'verification_required';
    case 'successful':
    case 'success':
    case 'verified':
    case 'completed':
    case 'paid':
    case 'settled':
    case '':
      // Verified `support.created` webhooks default to successful when no adverse status field is sent.
      return 'successful';
    default:
      return 'verification_required';
  }
}

export class SupportKoriBackendAdapter implements DonationProviderBackendAdapter {
  readonly providerId = 'supportkori';
  readonly providerName = 'SupportKori';

  async verifyWebhookSignature(
    req: WebhookHttpRequestData,
    config: ProviderWebhookConfig
  ): Promise<{ valid: boolean; reason?: string }> {
    if (!config.webhookSecret) {
      return { valid: false, reason: 'Webhook secret not configured.' };
    }
    const signature = resolveHeader(req.headers, 'X-SupportKori-Signature');
    if (!signature) {
      return { valid: false, reason: 'Missing X-SupportKori-Signature header.' };
    }
    const ok = await verifyHmacSha256Signature(req.rawBody, signature, config.webhookSecret);
    if (!ok) {
      return { valid: false, reason: 'Invalid HMAC-SHA256 webhook signature.' };
    }
    return { valid: true };
  }

  parseWebhookEvent(
    req: WebhookHttpRequestData,
    config: ProviderWebhookConfig,
    nowMs: number = Date.now()
  ): { ok: true; event: NormalizedWebhookEvent } | { ok: false; statusCode: number; error: string } {
    let root: Record<string, unknown>;
    try {
      const parsed = JSON.parse(textDecoder.decode(req.rawBody));
      root = asRecord(parsed);
      if (Object.keys(root).length === 0) {
        return { ok: false, statusCode: 400, error: 'Webhook JSON payload must be an object.' };
      }
    } catch {
      return { ok: false, statusCode: 400, error: 'Malformed JSON webhook payload.' };
    }

    const data = asRecord(root.data);
    const metadata = asRecord(data.metadata);
    const creator = asRecord(data.creator);

    const eventId = firstNonEmptyString(root.event_id, root.id, data.event_id);
    if (!isValidSupportId(eventId)) {
      return { ok: false, statusCode: 400, error: 'Missing or invalid unique event_id.' };
    }

    const deliveryIdRaw = firstNonEmptyString(
      resolveHeader(req.headers, 'X-SupportKori-Delivery'),
      resolveHeader(req.headers, 'X-Request-Id'),
      root.delivery_id,
      data.delivery_id
    );
    const deliveryId = isValidSupportId(deliveryIdRaw) ? deliveryIdRaw : undefined;

    const eventType = firstNonEmptyString(root.event, root.type);
    const creatorIdentity = firstNonEmptyString(
      data.creator_slug,
      data.creator_username,
      data.creator_id,
      creator.slug,
      creator.username,
      creator.id,
      root.creator_slug,
      root.creator_username,
      root.creator_id
    ).toLowerCase();

    const sessionIdRaw = firstNonEmptyString(
      data.client_session,
      data.session_id,
      metadata.client_session,
      metadata.session_id,
      root.client_session,
      root.session_id
    );
    const sessionId = isValidSupportId(sessionIdRaw) ? sessionIdRaw : undefined;

    const providerTransactionId =
      firstNonEmptyString(
        data.transaction_id,
        data.support_id,
        data.payment_id,
        data.id,
        root.transaction_id
      ) || undefined;

    const rawStatus = firstNonEmptyString(data.status, root.status);
    const status = normalizeStatus(rawStatus);

    const livemodeRaw = root.livemode ?? data.livemode;
    const livemode = livemodeRaw === true;
    const livemodeMetadata: boolean | 'missing' =
      typeof livemodeRaw === 'boolean' ? livemodeRaw : 'missing';

    const headerTimestamp = resolveHeader(req.headers, 'X-SupportKori-Timestamp');
    const eventTimestampMs =
      parseTimestampMs(headerTimestamp) ??
      parseTimestampMs(root.created_at) ??
      parseTimestampMs(data.created_at);

    if (
      config.allowedMaxAgeSeconds &&
      config.allowedMaxAgeSeconds > 0 &&
      eventTimestampMs !== undefined
    ) {
      const ageMs = nowMs - eventTimestampMs;
      if (ageMs > config.allowedMaxAgeSeconds * 1000) {
        return {
          ok: false,
          statusCode: 400,
          error: 'Stale webhook timestamp rejected to prevent replay.',
        };
      }
      if (ageMs < -60_000) {
        return {
          ok: false,
          statusCode: 400,
          error: 'Webhook timestamp is too far in the future.',
        };
      }
    }

    // Strictly retain ONLY non-PII amount/currency display attributes.
    const amountRaw = data.amount_display ?? root.amount_display ?? data.amount ?? root.amount;
    const amountDisplay =
      typeof amountRaw === 'string'
        ? amountRaw.trim().slice(0, 32)
        : typeof amountRaw === 'number' && Number.isFinite(amountRaw)
          ? String(amountRaw)
          : undefined;
    const currencyRaw = firstNonEmptyString(data.currency, root.currency);
    const currency = currencyRaw ? currencyRaw.toUpperCase().slice(0, 8) : undefined;

    const structureDiagnostics = inspectWebhookStructure(root, Boolean(sessionId));

    return {
      ok: true,
      event: {
        eventId,
        deliveryId,
        eventType,
        creatorIdentity,
        livemode,
        livemodeMetadata,
        sessionId,
        providerTransactionId,
        status,
        amountDisplay,
        currency,
        providerId: config.providerId || this.providerId,
        providerName: config.providerName || this.providerName,
        eventTimestampMs,
        structureDiagnostics,
      },
    };
  }
}

/**
 * Optional external provider Verification API client.
 * Only executes HTTPS calls if SUPPORTKORI_VERIFY_API_URL + SUPPORTKORI_API_KEY are explicitly
 * configured; never guesses or fabricates undocumented SupportKori REST endpoints.
 */
export class ConfigurableHttpVerificationApiClient implements VerificationApiClient {
  constructor(
    private readonly verifyApiUrl: string,
    private readonly apiKey: string,
    private readonly timeoutMs = 6000
  ) {}

  async verifyTransaction(params: {
    providerTransactionId?: string;
    eventId: string;
    sessionId?: string;
  }): Promise<ProviderVerificationCheckResult> {
    if (!this.verifyApiUrl || !this.apiKey) {
      return { outcome: 'not_configured' };
    }
    let parsedUrl: URL;
    try {
      parsedUrl = new URL(this.verifyApiUrl);
    } catch {
      return { outcome: 'api_error', reason: 'Invalid verification API URL.' };
    }
    if (parsedUrl.protocol !== 'https:') {
      return { outcome: 'api_error', reason: 'Verification API must use HTTPS.' };
    }

    const lookupId = params.providerTransactionId || params.eventId;
    const targetUrl = new URL(parsedUrl.toString());
    targetUrl.searchParams.set('transaction_id', lookupId);
    if (params.sessionId) {
      targetUrl.searchParams.set('session_id', params.sessionId);
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), this.timeoutMs);
    try {
      const response = await fetch(targetUrl.toString(), {
        method: 'GET',
        headers: {
          Accept: 'application/json',
          Authorization: `Bearer ${this.apiKey}`,
        },
        redirect: 'error',
        signal: controller.signal,
      });
      if (!response.ok) {
        return {
          outcome: 'api_error',
          status: 'verification_required',
          reason: `Verification API returned HTTP ${response.status}.`,
        };
      }
      const json = asRecord(await response.json());
      const remoteStatus = normalizeStatus(firstNonEmptyString(json.status, 'verification_required'));
      if (json.verified === true && remoteStatus === 'successful') {
        return { outcome: 'confirmed', status: 'successful' };
      }
      return {
        outcome: 'unconfirmed',
        status: remoteStatus === 'successful' ? 'verification_required' : remoteStatus,
        reason: firstNonEmptyString(json.message) || 'Provider API has not confirmed payment.',
      };
    } catch (err) {
      return {
        outcome: 'api_error',
        status: 'verification_required',
        reason: err instanceof Error ? err.message : 'Verification API request failed.',
      };
    } finally {
      clearTimeout(timer);
    }
  }
}
