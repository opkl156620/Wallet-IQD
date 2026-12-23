/**
 * SQLite-backed Durable Object rate limiter (free tier).
 * One instance per key (IP + route group). Fixed-window counters live in
 * the DO's SQLite storage, so they survive restarts and are consistent
 * across Worker isolates.
 */
export class RateLimiter {
  private sql: SqlStorage;

  constructor(private ctx: DurableObjectState, _env: unknown) {
    this.sql = ctx.storage.sql;
    this.sql.exec(
      "CREATE TABLE IF NOT EXISTS buckets (key TEXT PRIMARY KEY, count INTEGER NOT NULL, reset_at INTEGER NOT NULL)",
    );
  }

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
    const existing = this.sql
      .exec("SELECT count, reset_at FROM buckets WHERE key = ?", body.key)
      .toArray()[0];
    if (!existing || Number(existing.reset_at) < now) {
      this.sql.exec(
        "INSERT INTO buckets (key, count, reset_at) VALUES (?, 1, ?) ON CONFLICT(key) DO UPDATE SET count = 1, reset_at = excluded.reset_at",
        body.key,
        now + body.windowSeconds * 1000,
      );
      return Response.json({ allowed: true, remaining: body.limit - 1 });
    }
    const count = Number(existing.count) + 1;
    this.sql.exec("UPDATE buckets SET count = ? WHERE key = ?", count, body.key);
    return Response.json({ allowed: count <= body.limit, remaining: Math.max(0, body.limit - count) });
  }
}
