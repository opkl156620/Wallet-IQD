import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { parseAmount } from "../lib/validate";
import { isFinancialEnabled, logAudit } from "../lib/index";

const withdrawals = new Hono<{ Bindings: Env }>();

withdrawals.get("/channels", async (c) => {
  await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("channels")
    .select("id, code, name_ar, name_en, kind, is_enabled, instructions")
    .eq("kind", "withdrawal")
    .eq("is_enabled", true)
    .order("sort_order");
  return c.json({ channels: data ?? [] });
});

/**
 * Withdrawal: the hold is created together with the request (Postgres RPC).
 * Cancellation is allowed only before payout starts.
 */
withdrawals.post("/", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Withdrawals are not enabled yet");
  const { user } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const body = await c.req.json().catch(() => null);
  const channelId = typeof body?.channel_id === "string" ? body.channel_id : "";
  const destination = typeof body?.destination === "string" ? body.destination.trim() : "";
  const amount = parseAmount(body?.amount);
  const pin = typeof body?.pin === "string" ? body.pin : "";
  const idempotencyKey = typeof body?.idempotency_key === "string" ? body.idempotency_key : "";
  if (!channelId || !destination || amount === null || !/^\d{6}$/.test(pin) || !idempotencyKey) {
    throw validationError("channel_id, destination, amount, 6-digit pin and idempotency_key are required");
  }
  const admin = createAdminClient(c.env);
  const { data, error } = await admin.rpc("create_withdrawal", {
    p_user_id: user.id,
    p_channel_id: channelId,
    p_destination: destination,
    p_amount: amount,
    p_pin: pin,
    p_idempotency_key: idempotencyKey,
  });
  if (error) {
    if (error.message.includes("PIN")) throw validationError("Incorrect PIN");
    if (error.message.includes("INSUFFICIENT")) throw new ApiError(422, "INSUFFICIENT_FUNDS", "Amount plus fee exceeds the available balance");
    if (error.message.includes("DUPLICATE")) throw new ApiError(409, "DUPLICATE_OPERATION", "This withdrawal was already created");
    if (error.message.includes("DESTINATION")) throw validationError("Withdrawal destination is not verified");
    throw new Error(error.message);
  }
  await logAudit(c.env, user.id, "withdrawal.created", "withdrawal", data?.withdrawal_id ?? "", { amount });
  return c.json(data);
});

withdrawals.post("/:id/cancel", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Withdrawals are not enabled yet");
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data, error } = await admin.rpc("cancel_withdrawal", {
    p_user_id: user.id,
    p_withdrawal_id: c.req.param("id"),
  });
  if (error) throw new ApiError(409, "INVALID_STATE", error.message);
  await logAudit(c.env, user.id, "withdrawal.cancelled", "withdrawal", c.req.param("id"), {});
  return c.json(data);
});

withdrawals.get("/mine", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("withdrawals")
    .select("id, amount, fee, status, destination, created_at")
    .eq("user_id", user.id)
    .order("created_at", { ascending: false })
    .limit(50);
  return c.json({ withdrawals: data ?? [] });
});

export default withdrawals;
