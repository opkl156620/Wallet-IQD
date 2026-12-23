import type { Env } from "../env";

/** Best-effort in-memory fallback when the Durable Object binding is absent. */
const buckets = new Map<string, { count: number; resetAt: number }>();

function memoryCheck(key: string, limit: number, windowMs: number): boolean {
  const now = Date.now();
  const bucket = buckets.get(key);
  if (!bucket || now > bucket.resetAt) {
    buckets.set(key, { count: 1, resetAt: now + windowMs });
    return true;
  }
  bucket.count += 1;
  return bucket.count <= limit;
}

/**
 * Rate-limit via the Durable Object when bound (consistent across isolates);
 * otherwise falls back to a per-isolate counter. Returns true if allowed.
 */
export async function checkRateLimit(
  env: Env,
  key: string,
  limit: number,
  windowSeconds: number,
): Promise<boolean> {
  try {
    if (env.RATE_LIMITER) {
      const id = env.RATE_LIMITER.idFromName(key);
      const res = await env.RATE_LIMITER.get(id).fetch("https://rate-limiter/check", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ key, limit, windowSeconds }),
      });
      if (res.ok) {
        const json = (await res.json()) as { allowed: boolean };
        return json.allowed;
      }
    }
  } catch {
    // fall through to in-memory
  }
  return memoryCheck(key, limit, windowSeconds * 1000);
}

export function clientIp(request: Request): string {
  return request.headers.get("CF-Connecting-IP") ?? "unknown";
}
