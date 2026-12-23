import { Hono } from "hono";
import type { Env } from "../env";
import { requireUser } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { ApiError, validationError } from "../lib/errors";
import { logAudit } from "../lib/index";

const activation = new Hono<{ Bindings: Env }>();

activation.get("/status", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("profiles")
    .select("status, wallet_number, is_activated")
    .eq("id", user.id)
    .maybeSingle();
  if (!data) throw new ApiError(404, "NOT_FOUND", "Profile not found");
  return c.json({
    status: data.status,
    has_wallet: Boolean(data.wallet_number),
    is_activated: Boolean(data.is_activated),
    needs_activation: data.status === "verified" && !data.is_activated,
  });
});

/** Sets the 6-digit PIN. The hash is computed server-side (RPC) and never
 *  stored or logged by the client. */
activation.post("/pin", async (c) => {
  const { user } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const pin = typeof body?.pin === "string" ? body.pin : "";
  if (!/^\d{6}$/.test(pin)) throw validationError("PIN must be exactly 6 digits");
  const admin = createAdminClient(c.env);
  const { data: profile } = await admin
    .from("profiles")
    .select("status")
    .eq("id", user.id)
    .maybeSingle();
  if (!profile || profile.status !== "verified") {
    throw new ApiError(403, "ACCOUNT_NOT_VERIFIED", "Verification is required before activation");
  }
  const { error } = await admin.rpc("set_pin", { p_user_id: user.id, p_pin: pin });
  if (error) throw new Error(error.message);
  await logAudit(c.env, user.id, "activation.pin_set", "profile", user.id, {});
  return c.json({ ok: true });
});

activation.post("/complete", async (c) => {
  const { user } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const deviceId = typeof body?.device_id === "string" ? body.device_id : "";
  const biometricEnabled = body?.biometric_enabled === true;
  if (!deviceId) throw validationError("device_id is required");
  const admin = createAdminClient(c.env);
  const { error } = await admin.rpc("complete_activation", {
    p_user_id: user.id,
    p_device_id: deviceId,
    p_biometric_enabled: biometricEnabled,
  });
  if (error) throw new ApiError(409, "INVALID_STATE", error.message);
  await logAudit(c.env, user.id, "activation.completed", "profile", user.id, {});
  return c.json({ ok: true, activated: true });
});

export default activation;
