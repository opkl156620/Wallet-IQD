import type { Context } from "hono";
import type { Env } from "../env";
import { ApiError, forbidden, unauthorized } from "./errors";
import { first, num, str, bool } from "./d1";
import { hashToken, isExpired } from "./password";
import { verifyAccessJwt } from "./access";

export interface AuthedUser {
  userId: string;
  email: string;
  sessionId: string;
}

export async function requireUser(c: Context<{ Bindings: Env }>): Promise<AuthedUser> {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!token) throw unauthorized();
  const tokenHash = await hashToken(token);
  const session = await first<{ user_id: string; expires_at: string; id: string }>(
    c.env.DB,
    "SELECT s.id, s.user_id, s.expires_at, u.email FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ?",
    [tokenHash],
  );
  if (!session || isExpired(session.expires_at)) throw unauthorized("Invalid or expired session");
  return { userId: session.user_id, email: str((session as unknown as Record<string, unknown>).email), sessionId: session.id };
}

/**
 * Owner-only admin API. The caller must present a valid Cloudflare Access
 * JWT (Cf-Access-Jwt-Assertion) issued under the Zero Trust policy that
 * enforces MFA, and the JWT email must match OWNER_EMAIL. The account must
 * also have role 'owner' in D1.
 */
export async function requireOwner(c: Context<{ Bindings: Env }>): Promise<{ email: string; userId: string | null }> {
  const assertion = c.req.header("Cf-Access-Jwt-Assertion") ?? "";
  if (!assertion || !c.env.ACCESS_TEAM_DOMAIN || !c.env.ACCESS_AUD || !c.env.OWNER_EMAIL) {
    throw forbidden("Cloudflare Access is required for owner actions");
  }
  let claims: Awaited<ReturnType<typeof verifyAccessJwt>>;
  try {
    claims = await verifyAccessJwt(assertion, c.env.ACCESS_TEAM_DOMAIN, c.env.ACCESS_AUD);
  } catch {
    throw forbidden("Cloudflare Access authentication failed");
  }
  if (claims.email.toLowerCase() !== c.env.OWNER_EMAIL.toLowerCase()) {
    throw forbidden("Owner access only");
  }
  const user = await first<{ id: string; role: string }>(
    c.env.DB,
    "SELECT id, role FROM users WHERE email = ? COLLATE NOCASE",
    [claims.email],
  );
  if (!user || user.role !== "owner") throw forbidden("Owner role not found");
  return { email: claims.email, userId: user.id };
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
