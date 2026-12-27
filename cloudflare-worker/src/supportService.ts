import {
  DonationProviderBackendAdapter,
  ProviderWebhookConfig,
  SupportTransactionStatus,
  VerificationApiClient,
  WebhookHttpRequestData,
  WebhookStructureDiagnostics,
} from './providers/types.js';
import {
  generateSessionId,
  generateSessionToken,
  isValidSupportId,
  sha256Hex,
  timingSafeEqualHex,
} from './providers/supportkori.js';
import { InMemoryRateLimiter, RateLimiter } from './security/rateLimiter.js';
import { SupportTransactionStore } from './storage/d1Store.js';

export interface ServiceHttpResponse {
  statusCode: number;
  body: Record<string, unknown>;
  headers?: Record<string, string>;
}

export interface SupportServiceConfig {
  webhookSecret: string;
  expectedEventType: string;
  expectedCreatorIdentity: string;
  requireLivemode: boolean;
  providerId?: string;
  providerName?: string;
  allowedMaxAgeSeconds?: number;
}

export interface OwnedSessionCredential {
  sessionId: string;
  sessionToken: string;
}

export function extractBearerToken(authorizationHeader: string | null | undefined): string | null {
  if (!authorizationHeader) return null;
  const trimmed = authorizationHeader.trim();
  if (!trimmed.toLowerCase().startsWith('bearer ')) return null;
  const token = trimmed.slice('bearer '.length).trim();
  if (!token || token.length < 32 || token.length > 256 || !/^[a-zA-Z0-9._-]+$/.test(token)) {
    return null;
  }
  return token;
}

export interface WebhookDiagnosticLog {
  component: 'supportkori_webhook';
  outcome:
    | 'rate_limited'
    | 'missing_webhook_secret'
    | 'invalid_signature'
    | 'invalid_payload'
    | 'ignored_unexpected_event_type'
    | 'rejected_creator_mismatch'
    | 'ignored_livemode_required'
    | 'duplicate_ignored'
    | 'persisted';
  reason?: 'unexpected_event_type' | 'livemode_required';
  statusCode: number;
  eventType?: string;
  livemode?: boolean | 'missing';
  creatorSlug?: string;
  processingStatus?: SupportTransactionStatus;
  verified?: boolean;
  structureDiagnostics?: WebhookStructureDiagnostics;
}

function sanitizeLogMeta(value: string | undefined): string {
  const cleaned = String(value ?? '')
    .replace(/[\r\n\t\x00-\x1f\x7f]/g, '')
    .trim()
    .slice(0, 64);
  return cleaned || 'missing';
}

function logWebhookDiagnostic(entry: WebhookDiagnosticLog): void {
  console.info(JSON.stringify(entry));
}

export class SupportWebhookAndStatusService {
  constructor(
    private readonly adapter: DonationProviderBackendAdapter,
    private readonly store: SupportTransactionStore,
    private readonly config: SupportServiceConfig,
    private readonly verificationApiClient?: VerificationApiClient,
    private readonly rateLimiter: RateLimiter = new InMemoryRateLimiter(),
    private readonly nowFn: () => number = () => Date.now()
  ) {}

  async createSession(params: {
    callerKey: string;
    requestedSessionId?: string;
    presentedToken?: string | null;
    providerId?: string;
  }): Promise<ServiceHttpResponse> {
    const rate = await this.rateLimiter.checkAndConsume(
      `create_session_${params.callerKey || 'anon'}`,
      20,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: {
          ok: false,
          error: 'Too many session creation requests.',
          retryAfterSeconds: rate.retryAfterSeconds,
        },
      };
    }

    const candidateId = params.requestedSessionId?.trim();
    if (candidateId && !isValidSupportId(candidateId)) {
      return {
        statusCode: 400,
        body: { ok: false, error: 'Invalid session_id format.' },
      };
    }

    const sessionId = candidateId || generateSessionId();
    const existing = await this.store.getSession(sessionId);
    if (existing) {
      if (!params.presentedToken) {
        return {
          statusCode: 403,
          body: { ok: false, error: 'Session identifier already exists.' },
        };
      }
      const presentedHash = await sha256Hex(params.presentedToken);
      if (!timingSafeEqualHex(presentedHash, existing.sessionTokenHash)) {
        return {
          statusCode: 403,
          body: { ok: false, error: 'Session capability token mismatch.' },
        };
      }
      return {
        statusCode: 200,
        body: {
          ok: true,
          sessionId: existing.sessionId,
          sessionToken: params.presentedToken,
          status: existing.status,
          verified: existing.verified,
        },
      };
    }

    const sessionToken = generateSessionToken();
    const sessionTokenHash = await sha256Hex(sessionToken);
    const session = await this.store.createPendingSession({
      sessionId,
      sessionTokenHash,
      providerId: params.providerId?.trim() || this.adapter.providerId,
      providerName: this.adapter.providerName,
      nowEpochMs: this.nowFn(),
    });

    return {
      statusCode: 200,
      body: {
        ok: true,
        sessionId: session.sessionId,
        sessionToken,
        status: session.status,
        verified: session.verified,
      },
    };
  }

  async getTransactionStatus(params: {
    callerKey: string;
    presentedToken: string | null;
    sessionId: string;
  }): Promise<ServiceHttpResponse> {
    if (!params.presentedToken) {
      return {
        statusCode: 401,
        body: {
          verified: false,
          status: 'pending',
          error: 'Session capability token required (Authorization: Bearer <sessionToken>).',
        },
      };
    }

    const rate = await this.rateLimiter.checkAndConsume(
      `status_${params.callerKey || 'anon'}`,
      60,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: {
          verified: false,
          status: 'pending',
          error: 'Rate limit exceeded.',
          retryAfterSeconds: rate.retryAfterSeconds,
        },
      };
    }

    const cleanSessionId = String(params.sessionId ?? '').trim();
    if (!isValidSupportId(cleanSessionId)) {
      return {
        statusCode: 400,
        body: {
          verified: false,
          status: 'failed',
          error: 'Invalid transaction session identifier.',
        },
      };
    }

    const session = await this.store.getSession(cleanSessionId);
    if (!session) {
      return {
        statusCode: 404,
        body: {
          verified: false,
          status: 'pending',
          message: 'Transaction session not found.',
        },
      };
    }

    const presentedHash = await sha256Hex(params.presentedToken);
    if (!timingSafeEqualHex(presentedHash, session.sessionTokenHash)) {
      return {
        statusCode: 403,
        body: {
          verified: false,
          status: 'failed',
          error: 'Forbidden: session token does not match this support session.',
        },
      };
    }

    return {
      statusCode: 200,
      body: {
        verified: session.verified && session.status === 'successful',
        status: session.status,
        eventId: session.eventId ?? null,
        eventType: session.eventType ?? null,
        amountDisplay: session.amountDisplay ?? null,
        currency: session.currency ?? null,
        verifiedAtEpochMs: session.verifiedAtEpochMs ?? null,
        message: session.message,
      },
    };
  }

  async getVerifiedHistory(params: {
    callerKey: string;
    credentials: OwnedSessionCredential[];
    limit?: number;
  }): Promise<ServiceHttpResponse> {
    if (!params.credentials || params.credentials.length === 0) {
      return {
        statusCode: 401,
        body: {
          items: [],
          error: 'Session capability credentials required to access support history.',
        },
      };
    }

    const rate = await this.rateLimiter.checkAndConsume(
      `history_${params.callerKey || 'anon'}`,
      30,
      60_000
    );
    if (!rate.allowed) {
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: {
          items: [],
          error: 'Rate limit exceeded.',
          retryAfterSeconds: rate.retryAfterSeconds,
        },
      };
    }

    const ownedSessionIds: string[] = [];
    for (const cred of params.credentials.slice(0, 25)) {
      const sessionId = String(cred?.sessionId ?? '').trim();
      const token = String(cred?.sessionToken ?? '').trim();
      if (!isValidSupportId(sessionId) || token.length < 32) continue;
      const session = await this.store.getSession(sessionId);
      if (!session) continue;
      const presentedHash = await sha256Hex(token);
      if (timingSafeEqualHex(presentedHash, session.sessionTokenHash)) {
        ownedSessionIds.push(session.sessionId);
      }
    }

    if (ownedSessionIds.length === 0) {
      return {
        statusCode: 403,
        body: {
          items: [],
          error: 'Forbidden: no valid owned support sessions supplied.',
        },
      };
    }

    const items = await this.store.listVerifiedHistoryBySessionIds(
      ownedSessionIds,
      params.limit ?? 25
    );
    return {
      statusCode: 200,
      body: { items },
    };
  }

  async handleWebhook(
    req: WebhookHttpRequestData,
    callerKey = 'webhook_global'
  ): Promise<ServiceHttpResponse> {
    const rate = await this.rateLimiter.checkAndConsume(`wh_${callerKey}`, 120, 60_000);
    if (!rate.allowed) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'rate_limited',
        statusCode: 429,
      });
      return {
        statusCode: 429,
        headers: { 'Retry-After': String(rate.retryAfterSeconds) },
        body: { accepted: false, error: 'Too many webhook requests.' },
      };
    }

    const adapterConfig: ProviderWebhookConfig = {
      webhookSecret: this.config.webhookSecret,
      expectedEventType: this.config.expectedEventType,
      expectedCreatorIdentity: this.config.expectedCreatorIdentity,
      requireLivemode: this.config.requireLivemode,
      providerId: this.config.providerId || this.adapter.providerId,
      providerName: this.config.providerName || this.adapter.providerName,
      allowedMaxAgeSeconds: this.config.allowedMaxAgeSeconds,
    };

    if (!adapterConfig.webhookSecret) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'missing_webhook_secret',
        statusCode: 500,
      });
      return {
        statusCode: 500,
        body: {
          accepted: false,
          error: 'Webhook secret is not configured in Cloudflare Worker secrets.',
        },
      };
    }

    const sigCheck = await this.adapter.verifyWebhookSignature(req, adapterConfig);
    if (!sigCheck.valid) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'invalid_signature',
        statusCode: 401,
      });
      return {
        statusCode: 401,
        body: { accepted: false, error: sigCheck.reason || 'Invalid webhook signature.' },
      };
    }

    const parsed = this.adapter.parseWebhookEvent(req, adapterConfig, this.nowFn());
    if (!parsed.ok) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'invalid_payload',
        statusCode: parsed.statusCode,
      });
      return {
        statusCode: parsed.statusCode,
        body: { accepted: false, error: parsed.error },
      };
    }

    const event = parsed.event;
    const safeEventType = sanitizeLogMeta(event.eventType);
    const safeCreatorSlug = sanitizeLogMeta(event.creatorIdentity);
    const safeLivemode = event.livemodeMetadata ?? (event.livemode ? true : 'missing');

    if (
      adapterConfig.expectedEventType &&
      event.eventType !== adapterConfig.expectedEventType
    ) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'ignored_unexpected_event_type',
        reason: 'unexpected_event_type',
        statusCode: 202,
        eventType: safeEventType,
        livemode: safeLivemode,
        creatorSlug: safeCreatorSlug,
        structureDiagnostics: event.structureDiagnostics,
      });
      return {
        statusCode: 202,
        body: {
          accepted: false,
          ignored: true,
          eventId: event.eventId,
          eventType: event.eventType,
          reason: 'unexpected_event_type',
        },
      };
    }

    const expectedCreator = adapterConfig.expectedCreatorIdentity.trim().toLowerCase();
    if (expectedCreator && (!event.creatorIdentity || event.creatorIdentity !== expectedCreator)) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'rejected_creator_mismatch',
        statusCode: 403,
        eventType: safeEventType,
        livemode: safeLivemode,
        creatorSlug: safeCreatorSlug,
        structureDiagnostics: event.structureDiagnostics,
      });
      return {
        statusCode: 403,
        body: {
          accepted: false,
          eventId: event.eventId,
          error: 'Creator identity mismatch.',
        },
      };
    }

    if (adapterConfig.requireLivemode && !event.livemode) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'ignored_livemode_required',
        reason: 'livemode_required',
        statusCode: 202,
        eventType: safeEventType,
        livemode: safeLivemode,
        creatorSlug: safeCreatorSlug,
        structureDiagnostics: event.structureDiagnostics,
      });
      return {
        statusCode: 202,
        body: {
          accepted: false,
          ignored: true,
          verified: false,
          status: 'test_mode',
          reason: 'livemode_required',
          eventId: event.eventId,
        },
      };
    }

    let finalStatus: SupportTransactionStatus = event.status;
    let verified = event.status === 'successful';
    let message =
      finalStatus === 'successful'
        ? 'Verified by server webhook.'
        : finalStatus === 'cancelled'
          ? "Looks like you haven't completed your support yet. No worries! You can always support Pocket PDF whenever you want."
          : finalStatus === 'failed'
            ? 'Support payment failed.'
            : finalStatus === 'verification_required'
              ? 'Payment requires manual or API verification before completion.'
              : 'Awaiting verified payment completion.';

    // Optional server-side verification API cross-check when explicitly configured.
    if (this.verificationApiClient && finalStatus === 'successful') {
      const apiCheck = await this.verificationApiClient.verifyTransaction({
        providerTransactionId: event.providerTransactionId,
        eventId: event.eventId,
        sessionId: event.sessionId,
      });
      if (apiCheck.outcome === 'api_error' || apiCheck.outcome === 'unconfirmed') {
        finalStatus = apiCheck.status ?? 'verification_required';
        verified = false;
        message =
          apiCheck.reason ||
          'Provider verification check could not confirm transaction yet.';
      }
    }

    const persisted = await this.store.processWebhookEvent({
      event,
      finalStatus,
      verified,
      message,
      nowEpochMs: this.nowFn(),
    });

    if (persisted.duplicate) {
      logWebhookDiagnostic({
        component: 'supportkori_webhook',
        outcome: 'duplicate_ignored',
        statusCode: 200,
        eventType: safeEventType,
        livemode: safeLivemode,
        creatorSlug: safeCreatorSlug,
        structureDiagnostics: event.structureDiagnostics,
      });
      return {
        statusCode: 200,
        body: {
          accepted: true,
          duplicate: true,
          eventId: event.eventId,
          deliveryId: event.deliveryId ?? null,
        },
      };
    }

    logWebhookDiagnostic({
      component: 'supportkori_webhook',
      outcome: 'persisted',
      statusCode: 200,
      eventType: safeEventType,
      livemode: safeLivemode,
      creatorSlug: safeCreatorSlug,
      processingStatus: finalStatus,
      verified,
      structureDiagnostics: event.structureDiagnostics,
    });
    return {
      statusCode: 200,
      body: {
        accepted: true,
        duplicate: false,
        eventId: event.eventId,
        status: finalStatus,
        verified,
        linkedSessionId: persisted.linkedSessionId ?? null,
      },
    };
  }
}
