import { NormalizedWebhookEvent, SupportTransactionStatus } from '../providers/types.js';
import { isValidSupportId } from '../providers/supportkori.js';
import { RateLimitDecision, RateLimiter } from '../security/rateLimiter.js';

export interface D1Meta {
  changes?: number;
}

export interface D1RunResult {
  success: boolean;
  meta: D1Meta;
}

export interface D1PreparedStatementLike {
  bind(...values: unknown[]): D1PreparedStatementLike;
  first<T = Record<string, unknown>>(): Promise<T | null>;
  run(): Promise<D1RunResult>;
  all<T = Record<string, unknown>>(): Promise<{ results: T[] }>;
}

export interface D1DatabaseLike {
  prepare(query: string): D1PreparedStatementLike;
  batch<T = unknown>(statements: D1PreparedStatementLike[]): Promise<T[]>;
}

export interface SupportSessionRecord {
  sessionId: string;
  sessionTokenHash: string;
  providerId: string;
  providerName: string;
  status: SupportTransactionStatus;
  verified: boolean;
  eventId?: string;
  eventType?: string;
  amountDisplay?: string;
  currency?: string;
  message: string;
  verifiedAtEpochMs?: number;
}

export interface VerifiedHistoryRecord {
  eventId: string;
  providerId: string;
  providerName: string;
  amountDisplay: string;
  currency: string;
  status: 'Verified';
  verifiedAtEpochMs: number;
}

export interface WebhookPersistenceResult {
  duplicate: boolean;
  linkedSessionId?: string;
}

export interface SupportTransactionStore {
  createPendingSession(params: {
    sessionId: string;
    sessionTokenHash: string;
    providerId: string;
    providerName: string;
    nowEpochMs: number;
  }): Promise<SupportSessionRecord>;
  getSession(sessionId: string): Promise<SupportSessionRecord | null>;
  listVerifiedHistoryBySessionIds(
    sessionIds: string[],
    limit: number
  ): Promise<VerifiedHistoryRecord[]>;
  processWebhookEvent(params: {
    event: NormalizedWebhookEvent;
    finalStatus: SupportTransactionStatus;
    verified: boolean;
    message: string;
    nowEpochMs: number;
  }): Promise<WebhookPersistenceResult>;
}

interface SessionRow {
  session_id: string;
  session_token_hash: string;
  provider_id: string;
  provider_name: string;
  status: string;
  verified: number;
  event_id: string | null;
  event_type: string | null;
  amount_display: string | null;
  currency: string | null;
  message: string;
  verified_at_ms: number | null;
}

interface RateLimitRow {
  count: number;
  reset_at_ms: number;
}

/**
 * Cloudflare D1 (SQLite) persistent store + D1 rate limiter.
 * Strictly uses parameterized SQL statements (`prepare(...).bind(...)`) to eliminate SQL injection.
 */
export class D1SupportTransactionStore implements SupportTransactionStore, RateLimiter {
  constructor(
    private readonly db: D1DatabaseLike,
    private readonly nowFn: () => number = () => Date.now()
  ) {}

  async checkAndConsume(
    bucketKey: string,
    maxRequests: number,
    windowMs: number
  ): Promise<RateLimitDecision> {
    const safeKey = bucketKey.replace(/[^a-zA-Z0-9_.:-]/g, '_').slice(0, 128);
    const now = this.nowFn();
    const nextResetAt = now + windowMs;

    await this.db
      .prepare(
        `INSERT INTO rate_limits (bucket_key, count, reset_at_ms, updated_at_ms)
         VALUES (?1, 1, ?2, ?3)
         ON CONFLICT(bucket_key) DO UPDATE SET
           count = CASE WHEN rate_limits.reset_at_ms <= ?3 THEN 1 ELSE rate_limits.count + 1 END,
           reset_at_ms = CASE WHEN rate_limits.reset_at_ms <= ?3 THEN ?2 ELSE rate_limits.reset_at_ms END,
           updated_at_ms = ?3`
      )
      .bind(safeKey, nextResetAt, now)
      .run();

    const row = await this.db
      .prepare('SELECT count, reset_at_ms FROM rate_limits WHERE bucket_key = ?1')
      .bind(safeKey)
      .first<RateLimitRow>();

    if (!row) {
      return { allowed: true, retryAfterSeconds: 0 };
    }
    if (row.count > maxRequests) {
      const retryAfterSeconds = Math.max(1, Math.ceil((row.reset_at_ms - now) / 1000));
      return { allowed: false, retryAfterSeconds };
    }
    return { allowed: true, retryAfterSeconds: 0 };
  }

  async createPendingSession(params: {
    sessionId: string;
    sessionTokenHash: string;
    providerId: string;
    providerName: string;
    nowEpochMs: number;
  }): Promise<SupportSessionRecord> {
    const initialMsg = 'Awaiting verified server webhook confirmation.';
    await this.db
      .prepare(
        `INSERT OR IGNORE INTO support_sessions (
          session_id, session_token_hash, provider_id, provider_name, status, verified,
          event_id, event_type, amount_display, currency, message, verified_at_ms,
          created_at_ms, updated_at_ms
        ) VALUES (?1, ?2, ?3, ?4, 'pending', 0, NULL, NULL, NULL, NULL, ?5, NULL, ?6, ?6)`
      )
      .bind(
        params.sessionId,
        params.sessionTokenHash,
        params.providerId,
        params.providerName,
        initialMsg,
        params.nowEpochMs
      )
      .run();

    const created = await this.getSession(params.sessionId);
    if (!created) {
      throw new Error('Failed to create or load support session in D1.');
    }
    return created;
  }

  async getSession(sessionId: string): Promise<SupportSessionRecord | null> {
    if (!isValidSupportId(sessionId)) return null;
    const row = await this.db
      .prepare(
        `SELECT session_id, session_token_hash, provider_id, provider_name, status, verified,
                event_id, event_type, amount_display, currency, message, verified_at_ms
         FROM support_sessions
         WHERE session_id = ?1`
      )
      .bind(sessionId)
      .first<SessionRow>();

    if (!row) return null;
    return {
      sessionId: row.session_id,
      sessionTokenHash: row.session_token_hash,
      providerId: row.provider_id,
      providerName: row.provider_name,
      status: (row.status || 'pending') as SupportTransactionStatus,
      verified: Number(row.verified) === 1,
      eventId: row.event_id ?? undefined,
      eventType: row.event_type ?? undefined,
      amountDisplay: row.amount_display ?? undefined,
      currency: row.currency ?? undefined,
      message: row.message || 'Awaiting verified server webhook confirmation.',
      verifiedAtEpochMs: row.verified_at_ms ?? undefined,
    };
  }

  async listVerifiedHistoryBySessionIds(
    sessionIds: string[],
    limit: number
  ): Promise<VerifiedHistoryRecord[]> {
    const cleanIds = Array.from(new Set(sessionIds.filter((id) => isValidSupportId(id)))).slice(0, 25);
    if (cleanIds.length === 0) return [];
    const safeLimit = Math.max(1, Math.min(50, limit));
    const placeholders = cleanIds.map((_, idx) => `?${idx + 1}`).join(', ');
    const query = `
      SELECT event_id, provider_id, provider_name, amount_display, currency, verified_at_ms
      FROM verified_transactions
      WHERE verified = 1 AND status = 'successful' AND session_id IN (${placeholders})
      ORDER BY verified_at_ms DESC
      LIMIT ?${cleanIds.length + 1}
    `;
    const result = await this.db
      .prepare(query)
      .bind(...cleanIds, safeLimit)
      .all<{
        event_id: string;
        provider_id: string;
        provider_name: string;
        amount_display: string | null;
        currency: string | null;
        verified_at_ms: number;
      }>();

    return (result.results ?? []).map((row) => ({
      eventId: row.event_id,
      providerId: row.provider_id || 'supportkori',
      providerName: row.provider_name || 'SupportKori',
      amountDisplay: row.amount_display || 'Support',
      currency: row.currency || '',
      status: 'Verified' as const,
      verifiedAtEpochMs: Number(row.verified_at_ms) || 0,
    }));
  }

  async processWebhookEvent(params: {
    event: NormalizedWebhookEvent;
    finalStatus: SupportTransactionStatus;
    verified: boolean;
    message: string;
    nowEpochMs: number;
  }): Promise<WebhookPersistenceResult> {
    const { event, finalStatus, verified, message, nowEpochMs } = params;

    if (event.deliveryId) {
      const existingDelivery = await this.db
        .prepare('SELECT event_id FROM webhook_events WHERE event_id = ?1 OR delivery_id = ?2 LIMIT 1')
        .bind(event.eventId, event.deliveryId)
        .first<{ event_id: string }>();
      if (existingDelivery) {
        return { duplicate: true };
      }
    }

    // Atomic idempotency claim: UNIQUE constraints on event_id and delivery_id prevent races.
    let insertEventRes: D1RunResult;
    try {
      insertEventRes = await this.db
        .prepare(
          `INSERT OR IGNORE INTO webhook_events (
            event_id, delivery_id, event_type, provider_id, status, verified, processed_at_ms
          ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)`
        )
        .bind(
          event.eventId,
          event.deliveryId ?? null,
          event.eventType,
          event.providerId,
          finalStatus,
          verified ? 1 : 0,
          nowEpochMs
        )
        .run();
    } catch {
      // UNIQUE constraint on delivery_id under concurrent replay
      return { duplicate: true };
    }

    if ((insertEventRes.meta?.changes ?? 0) === 0) {
      return { duplicate: true };
    }

    const txVerifiedAt = verified ? nowEpochMs : null;
    const txInsert = this.db
      .prepare(
        `INSERT OR IGNORE INTO verified_transactions (
          event_id, provider_id, provider_name, provider_transaction_id, session_id,
          status, verified, amount_display, currency, verified_at_ms, created_at_ms
        ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11)`
      )
      .bind(
        event.eventId,
        event.providerId,
        event.providerName,
        event.providerTransactionId ?? null,
        event.sessionId ?? null,
        finalStatus,
        verified ? 1 : 0,
        event.amountDisplay ?? null,
        event.currency ?? null,
        txVerifiedAt,
        nowEpochMs
      );

    if (event.sessionId && isValidSupportId(event.sessionId)) {
      const session = await this.getSession(event.sessionId);
      if (session) {
        if (session.status !== 'successful') {
          await this.db.batch([
            txInsert,
            this.db
              .prepare(
                `UPDATE support_sessions
                 SET status = ?1,
                     verified = ?2,
                     event_id = ?3,
                     event_type = ?4,
                     amount_display = COALESCE(?5, amount_display),
                     currency = COALESCE(?6, currency),
                     message = ?7,
                     verified_at_ms = CASE WHEN ?2 = 1 THEN ?8 ELSE verified_at_ms END,
                     updated_at_ms = ?8
                 WHERE session_id = ?9 AND status != 'successful'`
              )
              .bind(
                finalStatus,
                verified ? 1 : 0,
                event.eventId,
                event.eventType,
                event.amountDisplay ?? null,
                event.currency ?? null,
                message,
                nowEpochMs,
                session.sessionId
              ),
          ]);
        } else {
          await txInsert.run();
        }
        return { duplicate: false, linkedSessionId: session.sessionId };
      }
    }

    await txInsert.run();
    return { duplicate: false };
  }
}
