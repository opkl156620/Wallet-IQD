import type { Context } from "hono";
import type { User } from "@supabase/supabase-js";
import type { Env } from "../env";
import { createAdminClient, createUserClient } from "./supabase";
import { ApiError, forbidden, unauthorized } from "./errors";

export interface AuthedContext {
  user: User;
  accessToken: string;
}

export async function requireUser(c: Context<{ Bindings: Env }>): Promise<AuthedContext> {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (!token) throw unauthorized();
  const admin = createAdminClient(c.env);
  const { data, error } = await admin.auth.getUser(token);
  if (error || !data.user) throw unauthorized("Invalid or expired session");
  return { user: data.user, accessToken: token };
}

/**
 * Owner-only: the caller must be the pre-bound owner (OWNER_USER_ID),
 * have role 'owner' in profiles, and present an aal2 session (TOTP verified).
 * The aal claim is read from the JWT payload only after getUser() has
 * validated the token against Supabase.
 */
export async function requireOwner(c: Context<{ Bindings: Env }>): Promise<AuthedContext> {
  const authed = await requireUser(c);
  if (!c.env.OWNER_USER_ID || authed.user.id !== c.env.OWNER_USER_ID) {
    throw forbidden("Owner access only");
  }
  const payload = decodeJwtPayload(authed.accessToken);
  if (payload?.aal !== "aal2") {
    throw forbidden("MFA verification (aal2) required for owner actions");
  }
  const admin = createAdminClient(c.env);
  const { data, error } = await admin
    .from("profiles")
    .select("role")
    .eq("id", authed.user.id)
    .maybeSingle();
  if (error || data?.role !== "owner") throw forbidden("Owner role not found");
  return authed;
}

function decodeJwtPayload(token: string): Record<string, unknown> | null {
  try {
    const parts = token.split(".");
    if (parts.length !== 3 || !parts[1]) return null;
    const json = atob(parts[1].replace(/-/g, "+").replace(/_/g, "/"));
    return JSON.parse(json) as Record<string, unknown>;
  } catch {
    return null;
  }
}

export async function loadProfile(env: Env, userId: string) {
  const admin = createAdminClient(env);
  const { data, error } = await admin
    .from("profiles")
    .select("id, email, full_name, role, status, wallet_number, is_activated, created_at")
    .eq("id", userId)
    .maybeSingle();
  if (error) throw new Error(`profile load failed: ${error.message}`);
  return data;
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

export { createUserClient };
