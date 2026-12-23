/**
 * Owner admin authentication for the native admin APK.
 * Password + TOTP MFA (RFC 6238), verified server-side. Admin sessions are
 * separate D1 rows (kind='admin') with a 12-hour TTL. No web, no Access.
 */
import { Hono, type Context } from "hono";
import type { Env } from "../env";
import { batch, first, run, stmt } from "../lib/d1";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { hashSecret, hashToken, isoPlusSeconds, isExpired, newId, newToken, nowIso, timingSafeStringEqual, verifySecret } from "../lib/password";
import { generateSecret, otpauthUri, verifyTotp } from "../lib/totp";
import { checkRateLimit, clientIp } from "../lib/rateLimit";
import { logAudit, isTestEmail, isValidEmail } from "../lib/index";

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
  // No email allow-list: ownership is the role granted only via the
  // single-use secret enrollment (POST /admin/auth/owner-enroll).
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

const ENROLL_CONFIRM_TTL_SECONDS = 15 * 60;

/**
 * SINGLE-USE owner enrollment, step 1. Requires the Worker secret
 * (OWNER_ENROLLMENT_SECRET). Creates the owner account (email_verified,
 * since secret possession is the proof), a pending TOTP secret, and a
 * single-use confirmation token. The secret can be used exactly once:
 * any existing owner or enrollment row permanently closes enrollment.
 */
adminAuth.post("/owner-enroll", async (c) => {
  if (!(await checkRateLimit(c.env, `owner-enroll:${clientIp(c.req.raw)}`, 5, 60))) {
    throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  }
  const configured = c.env.OWNER_ENROLLMENT_SECRET;
  if (!configured || configured.length < 16) {
    throw featureDisabled("Owner enrollment is not configured");
  }
  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  const fullName = typeof body?.full_name === "string" ? body.full_name.trim() : "";
  const provided = typeof body?.enrollment_secret === "string" ? body.enrollment_secret : "";
  if (!isValidEmail(email) || isTestEmail(email)) throw validationError("Enter a valid email address");
  if (password.length < 12) throw validationError("Owner password must be at least 12 characters");
  if (!fullName) throw validationError("Full name is required");
  if (!timingSafeStringEqual(provided, configured)) {
    throw new ApiError(401, "UNAUTHORIZED", "Invalid enrollment secret");
  }
  const existingOwner = await first(c.env.DB, "SELECT id FROM users WHERE role = 'owner' LIMIT 1");
  if (existingOwner) throw new ApiError(409, "INVALID_STATE", "Owner is already enrolled");
  const existingEnrollment = await first(c.env.DB, "SELECT id FROM owner_enrollments LIMIT 1");
  if (existingEnrollment) throw new ApiError(409, "INVALID_STATE", "Owner enrollment has already been used");
  const existing = await first<{ id: string }>(c.env.DB, "SELECT id FROM users WHERE email = ? COLLATE NOCASE", [email]);
  if (existing) throw new ApiError(409, "VALIDATION_ERROR", "An account with this email already exists");

  const userId = newId();
  const mfaSecret = generateSecret();
  const confirmToken = newToken();
  const now = nowIso();
  await batch(c.env.DB, [
    stmt(
      c.env.DB,
      "INSERT INTO users (id, email, password_hash, full_name, role, status, email_verified, created_at, updated_at) VALUES (?, ?, ?, ?, 'owner', 'verified', 1, ?, ?)",
      [userId, email, await hashSecret(password), fullName, now, now],
    ),
    stmt(
      c.env.DB,
      "INSERT INTO owner_mfa (user_id, secret, enrolled, created_at) VALUES (?, ?, 0, ?)",
      [userId, mfaSecret, now],
    ),
    stmt(
      c.env.DB,
      "INSERT INTO owner_enrollments (id, user_id, token_hash, created_at, expires_at) VALUES (?, ?, ?, ?, ?)",
      [newId(), userId, await hashToken(confirmToken), now, isoPlusSeconds(ENROLL_CONFIRM_TTL_SECONDS)],
    ),
  ]);
  await logAudit(c.env, userId, "owner.enrollment_started", "user", userId, {});
  return c.json({
    enrollment_token: confirmToken,
    expires_in: ENROLL_CONFIRM_TTL_SECONDS,
    secret: mfaSecret,
    otpauth_uri: otpauthUri(email, mfaSecret),
    mfa_required: true,
  });
});

/** SINGLE-USE owner enrollment, step 2: confirm the TOTP from the QR code. */
adminAuth.post("/owner-enroll/confirm", async (c) => {
  if (!(await checkRateLimit(c.env, `owner-enroll-confirm:${clientIp(c.req.raw)}`, 10, 60))) {
    throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  }
  const body = await c.req.json().catch(() => null);
  const token = typeof body?.enrollment_token === "string" ? body.enrollment_token : "";
  const code = typeof body?.totp_code === "string" ? body.totp_code : "";
  if (!token || !code) throw validationError("enrollment_token and totp_code are required");
  const row = await first<{ id: string; user_id: string; expires_at: string; used_at: string | null }>(
    c.env.DB,
    "SELECT * FROM owner_enrollments WHERE token_hash = ?",
    [await hashToken(token)],
  );
  if (!row || row.used_at || isExpired(row.expires_at)) {
    throw new ApiError(401, "UNAUTHORIZED", "Enrollment token is invalid or expired");
  }
  const mfa = await first<{ secret: string; enrolled: number }>(
    c.env.DB,
    "SELECT secret, enrolled FROM owner_mfa WHERE user_id = ?",
    [row.user_id],
  );
  if (!mfa || mfa.enrolled || !(await verifyTotp(mfa.secret, code))) {
    throw new ApiError(401, "UNAUTHORIZED", "Invalid MFA code");
  }
  await batch(c.env.DB, [
    stmt(c.env.DB, "UPDATE owner_enrollments SET used_at = ? WHERE id = ?", [nowIso(), row.id]),
    stmt(c.env.DB, "UPDATE owner_mfa SET enrolled = 1, enrolled_at = ? WHERE user_id = ?", [nowIso(), row.user_id]),
  ]);
  await logAudit(c.env, row.user_id, "owner.enrollment_confirmed", "user", row.user_id, {});
  return c.json({ ok: true, mfa_enrolled: true });
});

export default adminAuth;
