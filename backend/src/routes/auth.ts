import { Hono } from "hono";
import type { Env } from "../env";
import { first, num, run, query } from "../lib/d1";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { hashSecret, hashToken, isoPlusSeconds, isExpired, newId, newToken, nowIso, verifySecret } from "../lib/password";
import { checkRateLimit, clientIp } from "../lib/rateLimit";
import { sendEmail } from "../lib/email";
import { isRegistrationEnabled, logAudit, isTestEmail, isValidEmail } from "../lib/index";
import { requireUser } from "../lib/auth";

const auth = new Hono<{ Bindings: Env }>();

const ACCESS_TTL_SECONDS = 3600;
const REFRESH_TTL_SECONDS = 30 * 24 * 3600;
const VERIFY_TTL_SECONDS = 24 * 3600;
const RESET_TTL_SECONDS = 3600;

interface SessionRow {
  id: string;
  user_id: string;
  token_hash: string;
  refresh_token_hash: string;
  expires_at: string;
  refresh_expires_at: string;
}

async function createSession(env: Env, userId: string): Promise<{ access_token: string; refresh_token: string; expires_in: number }> {
  const access = newToken();
  const refresh = newToken();
  await run(
    env.DB,
    "INSERT INTO sessions (id, user_id, token_hash, refresh_token_hash, expires_at, refresh_expires_at, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
    [newId(), userId, await hashToken(access), await hashToken(refresh), isoPlusSeconds(ACCESS_TTL_SECONDS), isoPlusSeconds(REFRESH_TTL_SECONDS), nowIso()],
  );
  return { access_token: access, refresh_token: refresh, expires_in: ACCESS_TTL_SECONDS };
}

function sessionJson(userId: string, email: string, session: { access_token: string; refresh_token: string; expires_in: number }) {
  return {
    user_id: userId,
    session: {
      ...session,
      token_type: "Bearer",
      user: { id: userId, email, aud: "authenticated" },
    },
  };
}

async function sendVerificationEmail(env: Env, userId: string, email: string): Promise<void> {
  const token = newToken();
  await run(
    env.DB,
    "INSERT INTO email_verification_tokens (id, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?)",
    [newId(), userId, await hashToken(token), isoPlusSeconds(VERIFY_TTL_SECONDS)],
  );
  const link = `${env.SITE_URL.replace(/\/$/, "")}/auth/verify-email?token=${encodeURIComponent(token)}`;
  await sendEmail(env, email, "Confirm your WASLAYN account", `Welcome to WASLAYN. Confirm your email:\n\n${link}\n\nThis link expires in 24 hours.`);
}

auth.post("/sign-up", async (c) => {
  if (!isRegistrationEnabled(c.env)) throw featureDisabled("Registration is disabled");
  if (!(await checkRateLimit(c.env, `signup:${clientIp(c.req.raw)}`, 10, 60))) {
    throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  }
  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  const fullName = typeof body?.full_name === "string" ? body.full_name.trim() : "";
  if (!isValidEmail(email) || isTestEmail(email)) throw validationError("Enter a valid email address");
  if (password.length < 8) throw validationError("Password must be at least 8 characters");
  if (!fullName) throw validationError("Full name is required");

  const existing = await first<{ id: string }>(c.env.DB, "SELECT id FROM users WHERE email = ? COLLATE NOCASE", [email]);
  if (existing) throw new ApiError(409, "VALIDATION_ERROR", "An account with this email already exists");

  const userId = newId();
  // Owner bootstrap: the configured OWNER_EMAIL is the sole owner account.
  // The owner is trusted by email configuration (not by any client flag) and
  // still requires a password + TOTP MFA for admin access.
  const isOwner = c.env.OWNER_EMAIL && email === c.env.OWNER_EMAIL.toLowerCase();
  await run(
    c.env.DB,
    "INSERT INTO users (id, email, password_hash, full_name, role, status, email_verified, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'pending_kyc', ?, ?, ?)",
    [userId, email, await hashSecret(password), fullName, isOwner ? "owner" : "customer", isOwner ? 1 : 0, nowIso(), nowIso()],
  );
  await sendVerificationEmail(c.env, userId, email);
  await logAudit(c.env, userId, "auth.sign_up", "user", userId, {});
  // No session until the email is confirmed.
  return c.json({ user_id: userId, session: null, email_confirmation_required: !isOwner });
});

auth.post("/verify-email", async (c) => {
  const body = await c.req.json().catch(() => null);
  const token = typeof body?.token === "string" ? body.token : "";
  if (!token) throw validationError("token is required");
  const row = await first<{ id: string; user_id: string; expires_at: string; used_at: string | null }>(
    c.env.DB,
    "SELECT * FROM email_verification_tokens WHERE token_hash = ?",
    [await hashToken(token)],
  );
  if (!row || row.used_at || isExpired(row.expires_at)) {
    throw new ApiError(422, "VALIDATION_ERROR", "Verification link is invalid or expired");
  }
  await run(c.env.DB, "UPDATE email_verification_tokens SET used_at = ? WHERE id = ?", [nowIso(), row.id]);
  await run(c.env.DB, "UPDATE users SET email_verified = 1, updated_at = ? WHERE id = ?", [nowIso(), row.user_id]);
  return c.json({ ok: true, verified: true });
});

auth.post("/sign-in", async (c) => {
  if (!(await checkRateLimit(c.env, `signin:${clientIp(c.req.raw)}`, 20, 60))) {
    throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  }
  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!email || !password) throw validationError("Email and password are required");
  const user = await first<{ id: string; email: string; password_hash: string; email_verified: number }>(
    c.env.DB, "SELECT id, email, password_hash, email_verified FROM users WHERE email = ? COLLATE NOCASE", [email],
  );
  if (!user || !(await verifySecret(password, user.password_hash))) {
    throw new ApiError(401, "UNAUTHORIZED", "Invalid email or password");
  }
  if (!user.email_verified) throw new ApiError(403, "UNAUTHORIZED", "Email not confirmed yet");
  const session = await createSession(c.env, user.id);
  return c.json(sessionJson(user.id, user.email, session));
});

auth.post("/refresh", async (c) => {
  const body = await c.req.json().catch(() => null);
  const refreshToken = typeof body?.refresh_token === "string" ? body.refresh_token : "";
  if (!refreshToken) throw validationError("refresh_token is required");
  const row = await first<Record<string, unknown>>(
    c.env.DB, "SELECT * FROM sessions WHERE refresh_token_hash = ?", [await hashToken(refreshToken)],
  ) as SessionRow | null;
  if (!row || isExpired(row.refresh_expires_at)) throw new ApiError(401, "UNAUTHORIZED", "Session expired");
  // Rotate: delete the old session and issue a fresh pair.
  await run(c.env.DB, "DELETE FROM sessions WHERE id = ?", [row.id]);
  const user = await first<{ id: string; email: string }>(c.env.DB, "SELECT id, email FROM users WHERE id = ?", [row.user_id]);
  if (!user) throw new ApiError(401, "UNAUTHORIZED", "Session expired");
  const session = await createSession(c.env, user.id);
  return c.json({ session: { ...session, token_type: "Bearer", user: { id: user.id, email: user.email, aud: "authenticated" } } });
});

auth.post("/sign-out", async (c) => {
  const { sessionId } = await requireUser(c);
  await run(c.env.DB, "DELETE FROM sessions WHERE id = ?", [sessionId]);
  return c.json({ ok: true });
});

auth.post("/change-password", async (c) => {
  const { userId } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const password = typeof body?.password === "string" ? body.password : "";
  if (password.length < 8) throw validationError("Password must be at least 8 characters");
  await run(c.env.DB, "UPDATE users SET password_hash = ?, updated_at = ? WHERE id = ?", [await hashSecret(password), nowIso(), userId]);
  // Revoke all other sessions for safety.
  await run(c.env.DB, "DELETE FROM sessions WHERE user_id = ?", [userId]);
  await logAudit(c.env, userId, "auth.password_change", "user", userId, {});
  return c.json({ ok: true });
});

auth.post("/forgot-password", async (c) => {
  if (!(await checkRateLimit(c.env, `forgot:${clientIp(c.req.raw)}`, 5, 60))) {
    throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  }
  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  if (!isValidEmail(email)) throw validationError("Enter a valid email address");
  const user = await first<{ id: string; email: string }>(c.env.DB, "SELECT id, email FROM users WHERE email = ? COLLATE NOCASE", [email]);
  // Always answer the same way to avoid account enumeration.
  if (user) {
    const token = newToken();
    await run(
      c.env.DB,
      "INSERT INTO password_reset_tokens (id, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?)",
      [newId(), user.id, await hashToken(token), isoPlusSeconds(RESET_TTL_SECONDS)],
    );
    const link = `${c.env.SITE_URL.replace(/\/$/, "")}/auth/reset-password?token=${encodeURIComponent(token)}`;
    await sendEmail(c.env, user.email, "Reset your WASLAYN password", `Reset your password:\n\n${link}\n\nThis link expires in 1 hour. If you did not request this, ignore it.`);
  }
  return c.json({ ok: true });
});

auth.post("/reset-password", async (c) => {
  const body = await c.req.json().catch(() => null);
  const token = typeof body?.token === "string" ? body.token : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!token || password.length < 8) throw validationError("Valid token and an 8+ character password are required");
  const row = await first<{ id: string; user_id: string; expires_at: string; used_at: string | null }>(
    c.env.DB, "SELECT * FROM password_reset_tokens WHERE token_hash = ?", [await hashToken(token)],
  );
  if (!row || row.used_at || isExpired(row.expires_at)) {
    throw new ApiError(422, "VALIDATION_ERROR", "Reset link is invalid or expired");
  }
  await run(c.env.DB, "UPDATE password_reset_tokens SET used_at = ? WHERE id = ?", [nowIso(), row.id]);
  await run(c.env.DB, "UPDATE users SET password_hash = ?, updated_at = ? WHERE id = ?", [await hashSecret(password), nowIso(), row.user_id]);
  await run(c.env.DB, "DELETE FROM sessions WHERE user_id = ?", [row.user_id]);
  return c.json({ ok: true });
});

export { num, query };
export default auth;
