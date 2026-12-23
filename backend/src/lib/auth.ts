import type { Context } from "hono";
import type { Env } from "../env";
import { ApiError, forbidden, unauthorized } from "./errors";
import { first, num, str, bool } from "./d1";
import { hashToken, isExpired } from "./password";

export interface AuthedUser {
  userId: string;
  email: string;
  sessionId: string;
}

/** Customer session: Bearer token -> hashed lookup in D1 (kind = 'customer'). */
export async function requireUser(c: Context<{ Bindings: Env }>): Promise<AuthedUser> {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!token) throw unauthorized();
  const session = await first<Record<string, unknown>>(
    c.env.DB,
    "SELECT s.id, s.user_id, s.expires_at, u.email FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ? AND s.kind = 'customer'",
    [await hashToken(token)],
  );
  if (!session || isExpired(str(session.expires_at))) throw unauthorized("Invalid or expired session");
  return { userId: str(session.user_id), email: str(session.email), sessionId: str(session.id) };
}

/**
 * Owner-only admin API. The caller must present an admin session created by
 * POST /admin/auth/login (password + enrolled TOTP MFA). The account must
 * also have role 'owner' in D1. No web/Access dependency — native APK only.
 */
export async function requireOwner(c: Context<{ Bindings: Env }>): Promise<{ email: string; userId: string }> {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!token) throw forbidden("Admin authentication required");
  const session = await first<Record<string, unknown>>(
    c.env.DB,
    "SELECT s.id, s.user_id, s.expires_at, u.email, u.role FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ? AND s.kind = 'admin'",
    [await hashToken(token)],
  );
  if (!session || isExpired(str(session.expires_at))) throw forbidden("Admin session expired");
  if (str(session.role) !== "owner") throw forbidden("Owner access only");
  if (str(session.email).toLowerCase() !== (c.env.OWNER_EMAIL ?? "").toLowerCase()) {
    throw forbidden("Owner access only");
  }
  const mfa = await first<{ enrolled: number }>(c.env.DB, "SELECT enrolled FROM owner_mfa WHERE user_id = ?", [str(session.user_id)]);
  if (!mfa || !bool(mfa.enrolled)) throw forbidden("MFA enrollment is required for admin actions");
  return { email: str(session.email), userId: str(session.user_id) };
}

export interface ProfileRow {
  id: string;
  email: string;
  full_name: string;
  role: string;
  status: string;
  wallet_number: string | null;
  is_activated: boolean;
  created_at: string;
}

export async function loadProfile(env: Env, userId: string): Promise<ProfileRow | null> {
  const row = await first<Record<string, unknown>>(
    env.DB,
    "SELECT id, email, full_name, role, status, wallet_number, is_activated, created_at FROM users WHERE id = ?",
    [userId],
  );
  if (!row) return null;
  return {
    id: str(row.id),
    email: str(row.email),
    full_name: str(row.full_name),
    role: str(row.role),
    status: str(row.status),
    wallet_number: row.wallet_number == null ? null : str(row.wallet_number),
    is_activated: bool(row.is_activated),
    created_at: str(row.created_at),
  };
}

/** Require a verified + activated profile before any money operation. */
export async function requireActivatedProfile(env: Env, userId: string) {
  const profile = await loadProfile(env, userId);
  if (!profile) throw unauthorized("Profile not found");
  if (profile.status !== "verified") {
    throw new ApiError(403, "ACCOUNT_NOT_VERIFIED", "KYC verification is required");
  }
  if (!profile.is_activated || !profile.wallet_number) {
    throw new ApiError(403, "ACCOUNT_NOT_ACTIVATED", "Account activation is required");
  }
  return profile;
}

export { num };
