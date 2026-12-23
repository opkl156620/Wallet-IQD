/**
 * Owner admin authentication for the native admin APK.
 * Password + TOTP MFA (RFC 6238), verified server-side. Admin sessions are
 * separate D1 rows (kind='admin') with a 12-hour TTL. No web, no Access.
 */
import { Hono, type Context } from "hono";
import type { Env } from "../env";
import { first, run } from "../lib/d1";
import { ApiError, validationError } from "../lib/errors";
import { hashToken, isoPlusSeconds, newId, newToken, nowIso, verifySecret } from "../lib/password";
import { generateSecret, otpauthUri, verifyTotp } from "../lib/totp";
import { checkRateLimit, clientIp } from "../lib/rateLimit";
import { logAudit } from "../lib/index";

const adminAuth = new Hono<{ Bindings: Env }>();

const ADMIN_TTL_SECONDS = 12 * 3600;

adminAuth.post("/login", async (c) => {
  if (!(await checkRateLimit(c.env, `admin-login:${clientIp(c.req.raw)}`, 10, 60))) {
    throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  }
  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  const code = typeof body?.totp_code === "string" ? body.totp_code : "";
  if (!email || !password) throw validationError("Email and password are required");
  if (!c.env.OWNER_EMAIL || email !== c.env.OWNER_EMAIL.toLowerCase()) {
    throw new ApiError(401, "UNAUTHORIZED", "Invalid email or password");
  }
  const user = await first<{ id: string; email: string; password_hash: string; role: string }>(
    c.env.DB, "SELECT id, email, password_hash, role FROM users WHERE email = ? COLLATE NOCASE", [email],
  );
  if (!user || user.role !== "owner" || !(await verifySecret(password, user.password_hash))) {
    throw new ApiError(401, "UNAUTHORIZED", "Invalid email or password");
  }
  const mfa = await first<{ secret: string; enrolled: number }>(
    c.env.DB, "SELECT secret, enrolled FROM owner_mfa WHERE user_id = ?", [user.id],
  );
  if (mfa?.enrolled) {
    if (!code || !(await verifyTotp(mfa.secret, code))) {
      throw new ApiError(401, "UNAUTHORIZED", "Invalid MFA code");
    }
  }
  const access = newToken();
  const sessionId = newId();
  await run(
    c.env.DB,
    "INSERT INTO sessions (id, user_id, token_hash, refresh_token_hash, kind, expires_at, refresh_expires_at, created_at) VALUES (?, ?, ?, ?, 'admin', ?, ?, ?)",
    [sessionId, user.id, await hashToken(access), await hashToken(newToken()), isoPlusSeconds(ADMIN_TTL_SECONDS), isoPlusSeconds(ADMIN_TTL_SECONDS), nowIso()],
  );
  await logAudit(c.env, user.id, "admin.login", "user", user.id, {});
  return c.json({
    access_token: access,
    expires_in: ADMIN_TTL_SECONDS,
    mfa_enrolled: Boolean(mfa?.enrolled),
    user: { id: user.id, email: user.email, role: user.role },
  });
});

/** Start MFA enrollment: stores a secret, returns the otpauth URI for QR scan. */
adminAuth.post("/enroll", async (c) => {
  const { userId } = await requireAdminSession(c);
  const user = await first<{ id: string; email: string }>(c.env.DB, "SELECT id, email FROM users WHERE id = ?", [userId]);
  if (!user) throw new ApiError(401, "UNAUTHORIZED", "Admin session invalid");
  const secret = generateSecret();
  await run(
    c.env.DB,
    "INSERT INTO owner_mfa (user_id, secret, enrolled, created_at) VALUES (?, ?, 0, ?) ON CONFLICT(user_id) DO UPDATE SET secret = excluded.secret, enrolled = 0",
    [user.id, secret, nowIso()],
  );
  return c.json({ secret, otpauth_uri: otpauthUri(user.email, secret) });
});

adminAuth.post("/enroll/confirm", async (c) => {
  const { userId } = await requireAdminSession(c);
  const body = await c.req.json().catch(() => null);
  const code = typeof body?.code === "string" ? body.code : "";
  const mfa = await first<{ secret: string }>(c.env.DB, "SELECT secret FROM owner_mfa WHERE user_id = ?", [userId]);
  if (!mfa || !(await verifyTotp(mfa.secret, code))) {
    throw new ApiError(401, "UNAUTHORIZED", "Invalid MFA code");
  }
  await run(c.env.DB, "UPDATE owner_mfa SET enrolled = 1, enrolled_at = ? WHERE user_id = ?", [nowIso(), userId]);
  await logAudit(c.env, userId, "admin.mfa_enrolled", "user", userId, {});
  return c.json({ ok: true, mfa_enrolled: true });
});

adminAuth.post("/logout", async (c) => {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (token) {
    await run(c.env.DB, "DELETE FROM sessions WHERE token_hash = ? AND kind = 'admin'", [await hashToken(token)]);
  }
  return c.json({ ok: true });
});

adminAuth.get("/me", async (c) => {
  const { userId } = await requireAdminSession(c);
  const user = await first<{ id: string; email: string; role: string }>(c.env.DB, "SELECT id, email, role FROM users WHERE id = ?", [userId]);
  const mfa = await first<{ enrolled: number }>(c.env.DB, "SELECT enrolled FROM owner_mfa WHERE user_id = ?", [userId]);
  return c.json({ user, mfa_enrolled: Boolean(mfa?.enrolled) });
});

/** Lightweight session check for enrollment (login without MFA is allowed). */
async function requireAdminSession(c: Context<{ Bindings: Env }>): Promise<{ userId: string }> {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!token) throw new ApiError(401, "UNAUTHORIZED", "Admin authentication required");
  const session = await first<{ user_id: string; expires_at: string }>(
    c.env.DB, "SELECT user_id, expires_at FROM sessions WHERE token_hash = ? AND kind = 'admin'", [await hashToken(token)],
  );
  if (!session || Date.parse(session.expires_at) <= Date.now()) {
    throw new ApiError(401, "UNAUTHORIZED", "Admin session expired");
  }
  return { userId: session.user_id };
}

export default adminAuth;
