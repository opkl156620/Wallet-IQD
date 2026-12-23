import { Hono } from "hono";
import type { Env } from "../env";
import { requireUser } from "../lib/auth";
import { first } from "../lib/d1";
import { ApiError, validationError } from "../lib/errors";
import { completeActivation, setPin, FinanceError } from "../lib/finance";
import { logAudit } from "../lib/index";

const activation = new Hono<{ Bindings: Env }>();

activation.get("/status", async (c) => {
  const { userId } = await requireUser(c);
  const row = await first<{ status: string; wallet_number: string | null; is_activated: number }>(
    c.env.DB, "SELECT status, wallet_number, is_activated FROM users WHERE id = ?", [userId],
  );
  if (!row) throw new ApiError(404, "NOT_FOUND", "Profile not found");
  return c.json({
    status: row.status,
    has_wallet: Boolean(row.wallet_number),
    is_activated: Boolean(row.is_activated),
    needs_activation: row.status === "verified" && !row.is_activated,
  });
});

activation.post("/pin", async (c) => {
  const { userId } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const pin = typeof body?.pin === "string" ? body.pin : "";
  if (!/^\d{6}$/.test(pin)) throw validationError("PIN must be exactly 6 digits");
  const row = await first<{ status: string }>(c.env.DB, "SELECT status FROM users WHERE id = ?", [userId]);
  if (!row || row.status !== "verified") {
    throw new ApiError(403, "ACCOUNT_NOT_VERIFIED", "Verification is required before activation");
  }
  await setPin(c.env.DB, userId, pin);
  await logAudit(c.env, userId, "activation.pin_set", "user", userId, {});
  return c.json({ ok: true });
});

activation.post("/complete", async (c) => {
  const { userId } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const deviceId = typeof body?.device_id === "string" ? body.device_id : "";
  const biometricEnabled = body?.biometric_enabled === true;
  if (!deviceId) throw validationError("device_id is required");
  try {
    await completeActivation(c.env.DB, userId, deviceId, biometricEnabled);
  } catch (error) {
    if (error instanceof FinanceError) throw new ApiError(409, "INVALID_STATE", error.message);
    throw error;
  }
  await logAudit(c.env, userId, "activation.completed", "user", userId, {});
  return c.json({ ok: true, activated: true });
});

export default activation;
