import {
  AdMobSsvService,
  DEFAULT_ADMOB_VERIFIER_KEYS_URL,
  fetchGoogleAdMobVerifierKeys,
  VerifierKeyFetcher,
} from './ads/admobSsvService.js';
import {
  ConfigurableHttpVerificationApiClient,
  SupportKoriBackendAdapter,
} from './providers/supportkori.js';
import { D1DatabaseLike, D1SupportTransactionStore } from './storage/d1Store.js';
import {
  extractBearerToken,
  OwnedSessionCredential,
  ServiceHttpResponse,
  SupportWebhookAndStatusService,
} from './supportService.js';

export interface Env {
  DB: D1DatabaseLike;
  SUPPORTKORI_WEBHOOK_SECRET?: string;
  SUPPORTKORI_EXPECTED_EVENT?: string;
  SUPPORTKORI_CREATOR_SLUG?: string;
  SUPPORTKORI_REQUIRE_LIVEMODE?: string;
  SUPPORTKORI_ALLOWED_MAX_AGE_SECONDS?: string;
  SUPPORTKORI_VERIFY_API_URL?: string;
  SUPPORTKORI_API_KEY?: string;
  ADMOB_EXPECTED_AD_UNIT_ID?: string;
  ADMOB_VERIFIER_KEYS_URL?: string;
  ADMOB_SSV_ALLOWED_MAX_AGE_SECONDS?: string;
}

const MAX_BODY_BYTES = 1024 * 1024; // 1 MiB

function resolveCallerKey(request: Request): string {
  const cfIp = request.headers.get('CF-Connecting-IP')?.trim();
  if (cfIp) return cfIp;
  const xff = request.headers.get('X-Forwarded-For')?.split(',')[0]?.trim();
  return xff || 'unknown';
}

function buildJsonResponse(res: ServiceHttpResponse): Response {
  const headers = new Headers({
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
    ...(res.headers ?? {}),
  });
  return new Response(JSON.stringify(res.body), {
    status: res.statusCode,
    headers,
  });
}

async function readBoundedBytes(request: Request): Promise<{ ok: true; bytes: Uint8Array } | { ok: false; status: number; error: string }> {
  const contentLenRaw = request.headers.get('Content-Length');
  if (contentLenRaw) {
    const contentLen = Number(contentLenRaw);
    if (Number.isFinite(contentLen) && contentLen > MAX_BODY_BYTES) {
      return { ok: false, status: 413, error: 'Request payload exceeds 1 MiB limit.' };
    }
  }
  const buf = await request.arrayBuffer();
  const bytes = new Uint8Array(buf);
  if (bytes.byteLength > MAX_BODY_BYTES) {
    return { ok: false, status: 413, error: 'Request payload exceeds 1 MiB limit.' };
  }
  return { ok: true, bytes };
}

function headersToRecord(headers: Headers): Record<string, string | undefined> {
  const out: Record<string, string | undefined> = {};
  headers.forEach((value, key) => {
    out[key.toLowerCase()] = value;
  });
  return out;
}

export function createWorkerService(
  env: Env,
  nowFn: () => number = () => Date.now(),
  verifierKeyFetcher: VerifierKeyFetcher = fetchGoogleAdMobVerifierKeys
) {
  const store = new D1SupportTransactionStore(env.DB, nowFn);
  const verifyApiUrl = (env.SUPPORTKORI_VERIFY_API_URL ?? '').trim();
  const apiKey = (env.SUPPORTKORI_API_KEY ?? '').trim();
  const verificationClient =
    verifyApiUrl && apiKey
      ? new ConfigurableHttpVerificationApiClient(verifyApiUrl, apiKey)
      : undefined;

  const maxAgeParsed = Number.parseInt(env.SUPPORTKORI_ALLOWED_MAX_AGE_SECONDS ?? '300', 10);
  const service = new SupportWebhookAndStatusService(
    new SupportKoriBackendAdapter(),
    store,
    {
      webhookSecret: (env.SUPPORTKORI_WEBHOOK_SECRET ?? '').trim(),
      expectedEventType: (env.SUPPORTKORI_EXPECTED_EVENT ?? 'support.created').trim(),
      expectedCreatorIdentity: (env.SUPPORTKORI_CREATOR_SLUG ?? 'lynxia').trim().toLowerCase(),
      requireLivemode: (env.SUPPORTKORI_REQUIRE_LIVEMODE ?? 'true').trim().toLowerCase() !== 'false',
      allowedMaxAgeSeconds: Number.isFinite(maxAgeParsed) ? maxAgeParsed : 300,
    },
    verificationClient,
    store,
    nowFn
  );

  const ssvMaxAgeParsed = Number.parseInt(env.ADMOB_SSV_ALLOWED_MAX_AGE_SECONDS ?? '900', 10);
  const adMobSsvService = new AdMobSsvService(
    env.DB,
    store,
    {
      expectedAdUnitId: (
        env.ADMOB_EXPECTED_AD_UNIT_ID ?? 'ca-app-pub-1921514214121911/2538461907'
      ).trim(),
      verifierKeysUrl: (env.ADMOB_VERIFIER_KEYS_URL ?? DEFAULT_ADMOB_VERIFIER_KEYS_URL).trim(),
      allowedMaxAgeSeconds: Number.isFinite(ssvMaxAgeParsed) ? ssvMaxAgeParsed : 900,
    },
    verifierKeyFetcher,
    nowFn
  );

  return { service, store, adMobSsvService };
}

export async function handleWorkerFetch(
  request: Request,
  env: Env,
  nowFn: () => number = () => Date.now(),
  verifierKeyFetcher: VerifierKeyFetcher = fetchGoogleAdMobVerifierKeys
): Promise<Response> {
  try {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, '') || '/';
    const callerKey = resolveCallerKey(request);
    const { service, adMobSsvService } = createWorkerService(env, nowFn, verifierKeyFetcher);

    if (path === '/health' && request.method === 'GET') {
      return buildJsonResponse({
        statusCode: 200,
        body: { ok: true, service: 'pocket-pdf-support-worker' },
      });
    }

    if (path === '/admobSsvCallback' || path === '/webhook/admob-ssv') {
      if (request.method !== 'GET') {
        return buildJsonResponse({
          statusCode: 405,
          body: { accepted: false, error: 'Method Not Allowed' },
        });
      }
      const res = await adMobSsvService.handleSsvCallback({ url, callerKey });
      return buildJsonResponse(res);
    }

    if (path === '/createRewardAdSession') {
      if (request.method !== 'POST') {
        return buildJsonResponse({
          statusCode: 405,
          body: { ok: false, error: 'Method Not Allowed' },
        });
      }
      const bodyRead = await readBoundedBytes(request);
      if (!bodyRead.ok) {
        return buildJsonResponse({
          statusCode: bodyRead.status,
          body: { ok: false, error: bodyRead.error },
        });
      }
      let bodyObj: Record<string, unknown> = {};
      if (bodyRead.bytes.byteLength > 0) {
        try {
          const parsed = JSON.parse(new TextDecoder().decode(bodyRead.bytes));
          if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
            bodyObj = parsed as Record<string, unknown>;
          }
        } catch {
          return buildJsonResponse({
            statusCode: 400,
            body: { ok: false, error: 'Invalid JSON request body.' },
          });
        }
      }
      const res = await adMobSsvService.createRewardSession({
        callerKey,
        targetId:
          typeof bodyObj.target_id === 'string'
            ? bodyObj.target_id
            : typeof bodyObj.targetId === 'string'
              ? bodyObj.targetId
              : undefined,
        adUnitId:
          typeof bodyObj.ad_unit_id === 'string'
            ? bodyObj.ad_unit_id
            : typeof bodyObj.adUnitId === 'string'
              ? bodyObj.adUnitId
              : undefined,
      });
      return buildJsonResponse(res);
    }

    if (path === '/getRewardSsvStatus') {
      if (request.method !== 'GET') {
        return buildJsonResponse({
          statusCode: 405,
          body: { verified: false, error: 'Method Not Allowed' },
        });
      }
      const res = await adMobSsvService.getRewardSsvStatus({
        callerKey,
        sessionId: url.searchParams.get('session_id') ?? '',
        presentedToken: extractBearerToken(request.headers.get('Authorization')),
      });
      return buildJsonResponse(res);
    }

    if (path === '/claimRewardAdSession') {
      if (request.method !== 'POST') {
        return buildJsonResponse({
          statusCode: 405,
          body: { granted: false, error: 'Method Not Allowed' },
        });
      }
      const bodyRead = await readBoundedBytes(request);
      if (!bodyRead.ok) {
        return buildJsonResponse({
          statusCode: bodyRead.status,
          body: { granted: false, error: bodyRead.error },
        });
      }
      let sessionIdFromBody = '';
      if (bodyRead.bytes.byteLength > 0) {
        try {
          const parsed = JSON.parse(new TextDecoder().decode(bodyRead.bytes));
          if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
            const obj = parsed as Record<string, unknown>;
            sessionIdFromBody = String(obj.session_id ?? obj.sessionId ?? '').trim();
          }
        } catch {
          return buildJsonResponse({
            statusCode: 400,
            body: { granted: false, error: 'Invalid JSON request body.' },
          });
        }
      }
      const res = await adMobSsvService.claimRewardSession({
        callerKey,
        sessionId: sessionIdFromBody || (url.searchParams.get('session_id') ?? ''),
        presentedToken: extractBearerToken(request.headers.get('Authorization')),
      });
      return buildJsonResponse(res);
    }

    if (path === '/supportkoriWebhook' || path === '/webhook/supportkori') {
      if (request.method !== 'POST') {
        return buildJsonResponse({
          statusCode: 405,
          body: { accepted: false, error: 'Method Not Allowed' },
        });
      }
      const bodyRead = await readBoundedBytes(request);
      if (!bodyRead.ok) {
        return buildJsonResponse({
          statusCode: bodyRead.status,
          body: { accepted: false, error: bodyRead.error },
        });
      }
      const res = await service.handleWebhook(
        {
          rawBody: bodyRead.bytes,
          headers: headersToRecord(request.headers),
        },
        callerKey
      );
      return buildJsonResponse(res);
    }

    if (path === '/createSupportSession') {
      if (request.method !== 'POST') {
        return buildJsonResponse({
          statusCode: 405,
          body: { ok: false, error: 'Method Not Allowed' },
        });
      }
      const bodyRead = await readBoundedBytes(request);
      if (!bodyRead.ok) {
        return buildJsonResponse({
          statusCode: bodyRead.status,
          body: { ok: false, error: bodyRead.error },
        });
      }
      let bodyObj: Record<string, unknown> = {};
      if (bodyRead.bytes.byteLength > 0) {
        try {
          const parsed = JSON.parse(new TextDecoder().decode(bodyRead.bytes));
          if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
            bodyObj = parsed as Record<string, unknown>;
          }
        } catch {
          return buildJsonResponse({
            statusCode: 400,
            body: { ok: false, error: 'Invalid JSON request body.' },
          });
        }
      }
      const res = await service.createSession({
        callerKey,
        requestedSessionId:
          typeof bodyObj.session_id === 'string'
            ? bodyObj.session_id
            : typeof bodyObj.sessionId === 'string'
              ? bodyObj.sessionId
              : undefined,
        presentedToken: extractBearerToken(request.headers.get('Authorization')),
        providerId:
          typeof bodyObj.provider_id === 'string'
            ? bodyObj.provider_id
            : typeof bodyObj.providerId === 'string'
              ? bodyObj.providerId
              : undefined,
      });
      return buildJsonResponse(res);
    }

    if (path === '/getSupportTransactionStatus') {
      if (request.method !== 'GET') {
        return buildJsonResponse({
          statusCode: 405,
          body: { verified: false, status: 'failed', error: 'Method Not Allowed' },
        });
      }
      const res = await service.getTransactionStatus({
        callerKey,
        presentedToken: extractBearerToken(request.headers.get('Authorization')),
        sessionId: url.searchParams.get('session_id') ?? '',
      });
      return buildJsonResponse(res);
    }

    if (path === '/getVerifiedSupportHistory') {
      if (request.method === 'GET') {
        const token = extractBearerToken(request.headers.get('Authorization'));
        const sessionId = (url.searchParams.get('session_id') ?? '').trim();
        const creds: OwnedSessionCredential[] =
          token && sessionId ? [{ sessionId, sessionToken: token }] : [];
        const res = await service.getVerifiedHistory({ callerKey, credentials: creds });
        return buildJsonResponse(res);
      }
      if (request.method !== 'POST') {
        return buildJsonResponse({
          statusCode: 405,
          body: { items: [], error: 'Method Not Allowed' },
        });
      }
      const bodyRead = await readBoundedBytes(request);
      if (!bodyRead.ok) {
        return buildJsonResponse({
          statusCode: bodyRead.status,
          body: { items: [], error: bodyRead.error },
        });
      }
      let credentials: OwnedSessionCredential[] = [];
      try {
        const parsed =
          bodyRead.bytes.byteLength > 0
            ? JSON.parse(new TextDecoder().decode(bodyRead.bytes))
            : {};
        if (parsed && typeof parsed === 'object' && Array.isArray((parsed as Record<string, unknown>).sessions)) {
          credentials = ((parsed as Record<string, unknown>).sessions as unknown[])
            .filter(
              (entry): entry is Record<string, unknown> =>
                Boolean(entry && typeof entry === 'object' && !Array.isArray(entry))
            )
            .map((entry) => ({
              sessionId: String(entry.sessionId ?? entry.session_id ?? '').trim(),
              sessionToken: String(entry.sessionToken ?? entry.session_token ?? '').trim(),
            }))
            .filter((entry) => entry.sessionId && entry.sessionToken);
        }
      } catch {
        return buildJsonResponse({
          statusCode: 400,
          body: { items: [], error: 'Invalid JSON request body.' },
        });
      }
      const res = await service.getVerifiedHistory({ callerKey, credentials });
      return buildJsonResponse(res);
    }

    return buildJsonResponse({
      statusCode: 404,
      body: { ok: false, error: 'Route not found.' },
    });
  } catch {
    return buildJsonResponse({
      statusCode: 500,
      body: { ok: false, error: 'Internal support service error.' },
    });
  }
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    return handleWorkerFetch(request, env);
  },
};
