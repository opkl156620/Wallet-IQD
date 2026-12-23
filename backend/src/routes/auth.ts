import { Hono } from "hono";
import type { Env } from "../env";
import { createAdminClient, createAnonClient } from "../lib/supabase";
import {
  isRegistrationEnabled,
  isTestEmail,
  isValidEmail,
  rateLimit,
  clientIp,
  logAudit,
} from "../lib/index";
import { requireUser } from "../lib/auth";
import { ApiError, featureDisabled, validationError } from "../lib/errors";

const auth = new Hono<{ Bindings: Env }>();

auth.post("/sign-up", async (c) => {
  if (!isRegistrationEnabled(c.env)) throw featureDisabled("Registration is disabled");
  const ip = clientIp(c.req.raw);
  if (!rateLimit(`signup:${ip}`, 10, 60_000)) throw new ApiError(429, "RATE_LIMITED", "Too many attempts");

  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  const fullName = typeof body?.full_name === "string" ? body.full_name.trim() : "";
  if (!isValidEmail(email) || isTestEmail(email)) {
    throw validationError("Enter a valid email address");
  }
  if (password.length < 8) throw validationError("Password must be at least 8 characters");
  if (!fullName) throw validationError("Full name is required");

  const anon = createAnonClient(c.env);
  const { data, error } = await anon.auth.signUp({ email, password });
  if (error || !data.user) throw new ApiError(400, "VALIDATION_ERROR", error?.message ?? "Sign-up failed");
  if (!data.session) {
    // Email confirmation required by Supabase project settings.
    return c.json({ user_id: data.user.id, session: null, email_confirmation_required: true });
  }

  // Create the identity profile (no wallet, no balances) via the admin client.
  const admin = createAdminClient(c.env);
  const { error: profileError } = await admin.from("profiles").insert({
    id: data.user.id,
    email,
    full_name: fullName,
    role: "customer",
    status: "pending_kyc",
  });
  if (profileError) {
    await admin.auth.admin.deleteUser(data.user.id).catch(() => undefined);
    throw new ApiError(500, "INTERNAL_ERROR", "Could not create profile");
  }
  await logAudit(c.env, data.user.id, "auth.sign_up", "profile", data.user.id, {});
  return c.json({ user_id: data.user.id, session: data.session, email_confirmation_required: false });
});

auth.post("/sign-in", async (c) => {
  const ip = clientIp(c.req.raw);
  if (!rateLimit(`signin:${ip}`, 20, 60_000)) throw new ApiError(429, "RATE_LIMITED", "Too many attempts");
  const body = await c.req.json().catch(() => null);
  const email = typeof body?.email === "string" ? body.email.trim() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!email || !password) throw validationError("Email and password are required");
  const anon = createAnonClient(c.env);
  const { data, error } = await anon.auth.signInWithPassword({ email, password });
  if (error || !data.session) throw new ApiError(401, "UNAUTHORIZED", "Invalid email or password");
  return c.json({ user_id: data.user.id, session: data.session });
});

auth.post("/refresh", async (c) => {
  const body = await c.req.json().catch(() => null);
  const refreshToken = typeof body?.refresh_token === "string" ? body.refresh_token : "";
  if (!refreshToken) throw validationError("refresh_token is required");
  const anon = createAnonClient(c.env);
  const { data, error } = await anon.auth.refreshSession({ refresh_token: refreshToken });
  if (error || !data.session) throw new ApiError(401, "UNAUTHORIZED", "Session expired");
  return c.json({ session: data.session });
});

auth.post("/sign-out", async (c) => {
  const { accessToken } = await requireUser(c);
  const anon = createAnonClient(c.env);
  void accessToken;
  await anon.auth.signOut().catch(() => undefined);
  return c.json({ ok: true });
});

auth.post("/change-password", async (c) => {
  const { user, accessToken } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const password = typeof body?.password === "string" ? body.password : "";
  if (password.length < 8) throw validationError("Password must be at least 8 characters");
  const admin = createAdminClient(c.env);
  const { error } = await admin.auth.admin.updateUserById(user.id, { password });
  if (error) throw new ApiError(400, "VALIDATION_ERROR", error.message);
  void accessToken;
  await logAudit(c.env, user.id, "auth.password_change", "profile", user.id, {});
  return c.json({ ok: true });
});

export default auth;
