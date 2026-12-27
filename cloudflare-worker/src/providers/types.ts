export type SupportTransactionStatus =
  | 'pending'
  | 'successful'
  | 'failed'
  | 'cancelled'
  | 'verification_required';

export interface WebhookHttpRequestData {
  rawBody: Uint8Array;
  headers: Record<string, string | undefined>;
}

export interface ProviderWebhookConfig {
  webhookSecret: string;
  expectedEventType: string;
  expectedCreatorIdentity: string;
  requireLivemode: boolean;
  providerId: string;
  providerName: string;
  allowedMaxAgeSeconds?: number;
}

export type JsonValueType =
  | 'absent'
  | 'null'
  | 'string'
  | 'number'
  | 'boolean'
  | 'array'
  | 'object';

export interface PathTypeInfo {
  exists: boolean;
  type: JsonValueType;
}

export interface WebhookStructureDiagnostics {
  creatorPaths: Record<string, PathTypeInfo>;
  sessionPaths: Record<string, PathTypeInfo>;
  hasSessionReference: boolean;
}

export interface NormalizedWebhookEvent {
  eventId: string;
  deliveryId?: string;
  eventType: string;
  creatorIdentity: string;
  livemode: boolean;
  livemodeMetadata?: boolean | 'missing';
  sessionId?: string;
  providerTransactionId?: string;
  status: SupportTransactionStatus;
  amountDisplay?: string;
  currency?: string;
  providerId: string;
  providerName: string;
  eventTimestampMs?: number;
  structureDiagnostics?: WebhookStructureDiagnostics;
}

export interface ProviderVerificationCheckResult {
  outcome: 'confirmed' | 'unconfirmed' | 'api_error' | 'not_configured';
  status?: SupportTransactionStatus;
  reason?: string;
}

export interface VerificationApiClient {
  verifyTransaction(params: {
    providerTransactionId?: string;
    eventId: string;
    sessionId?: string;
  }): Promise<ProviderVerificationCheckResult>;
}

export interface DonationProviderBackendAdapter {
  readonly providerId: string;
  readonly providerName: string;
  verifyWebhookSignature(
    req: WebhookHttpRequestData,
    config: ProviderWebhookConfig
  ): Promise<{ valid: boolean; reason?: string }>;
  parseWebhookEvent(
    req: WebhookHttpRequestData,
    config: ProviderWebhookConfig,
    nowMs?: number
  ): { ok: true; event: NormalizedWebhookEvent } | { ok: false; statusCode: number; error: string };
}
