/**
 * Durable Object rate limiter: one instance per key (IP+route group).
 * Fixed-window counters held in memory; reset each window automatically.
 * Used so auth abuse is throttled consistently across Worker isolates.
 */
export class RateLimiter {
  private counters = new Map<string, { count: number; resetAt: number }>();

  async fetch(request: Request): Promise<Response> {
    if (request.method !== "POST") return new Response("Method not allowed", { status: 405 });
    const body = (await request.json().catch(() => null)) as {
      key?: string;
      limit?: number;
      windowSeconds?: number;
    } | null;
    if (!body?.key || !body.limit || !body.windowSeconds) {
      return Response.json({ error: "key, limit and windowSeconds required" }, { status: 400 });
    }
    const now = Date.now();
    const existing = this.counters.get(body.key);
    if (!existing || now > existing.resetAt) {
      this.counters.set(body.key, { count: 1, resetAt: now + body.windowSeconds * 1000 });
      return Response.json({ allowed: true, remaining: body.limit - 1 });
    }
    existing.count += 1;
    return Response.json({ allowed: existing.count <= body.limit, remaining: Math.max(0, body.limit - existing.count) });
  }
}
