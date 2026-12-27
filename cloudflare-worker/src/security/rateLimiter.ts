export interface RateLimitDecision {
  allowed: boolean;
  retryAfterSeconds: number;
}

export interface RateLimiter {
  checkAndConsume(
    bucketKey: string,
    maxRequests: number,
    windowMs: number
  ): Promise<RateLimitDecision>;
}

export class InMemoryRateLimiter implements RateLimiter {
  private readonly buckets = new Map<string, { count: number; resetAtMs: number }>();

  constructor(private readonly nowFn: () => number = () => Date.now()) {}

  async checkAndConsume(
    bucketKey: string,
    maxRequests: number,
    windowMs: number
  ): Promise<RateLimitDecision> {
    const now = this.nowFn();
    const existing = this.buckets.get(bucketKey);
    if (!existing || now >= existing.resetAtMs) {
      this.buckets.set(bucketKey, { count: 1, resetAtMs: now + windowMs });
      return { allowed: true, retryAfterSeconds: 0 };
    }
    if (existing.count >= maxRequests) {
      const retryAfterSeconds = Math.max(1, Math.ceil((existing.resetAtMs - now) / 1000));
      return { allowed: false, retryAfterSeconds };
    }
    existing.count += 1;
    return { allowed: true, retryAfterSeconds: 0 };
  }
}
