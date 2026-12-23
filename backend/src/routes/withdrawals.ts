import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { query } from "../lib/d1";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { parseAmount } from "../lib/validate";
import { cancelWithdrawal, createWithdrawal, FinanceError } from "../lib/finance";
import { isFinancialEnabled, logAudit } from "../lib/index";

const withdrawals = new Hono<{ Bindings: Env }>();

withdrawals.get("/channels", async (c) => {
  await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, code, name_ar, name_en, kind, is_enabled, instructions FROM channels WHERE kind = 'withdrawal' AND is_enabled = 1 ORDER BY sort_order",
  );
  return c.json({ channels: rows });
});

withdrawals.post("/", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Withdrawals are not enabled yet");
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const body = await c.req.json().catch(() => null);
  const channelId = typeof body?.channel_id === "string" ? body.channel_id : "";
  const destination = typeof body?.destination === "string" ? body.destination.trim() : "";
  const amount = parseAmount(body?.amount);
  const pin = typeof body?.pin === "string" ? body.pin : "";
  const idempotencyKey = typeof body?.idempotency_key === "string" ? body.idempotency_key : "";
  if (!channelId || !destination || amount === null || !/^\d{6}$/.test(pin) || !idempotencyKey) {
    throw validationError("channel_id, destination, amount, 6-digit pin and idempotency_key are required");
  }
  try {
    const result = await createWithdrawal(c.env.DB, { userId, channelId, destination, amount, pin, idempotencyKey });
    await logAudit(c.env, userId, "withdrawal.created", "withdrawal", result.withdrawal_id, { amount });
    return c.json(result);
  } catch (error) {
    if (error instanceof FinanceError) {
      if (error.code === "PIN") throw validationError("Incorrect PIN");
      if (error.code === "INSUFFICIENT") throw new ApiError(422, "INSUFFICIENT_FUNDS", "Amount plus fee exceeds the available balance");
      if (error.code === "DUPLICATE") throw new ApiError(409, "DUPLICATE_OPERATION", "This withdrawal was already created");
      if (error.code === "DESTINATION") throw validationError("Withdrawal destination is not verified");
    }
    throw error;
  }
});

withdrawals.post("/:id/cancel", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Withdrawals are not enabled yet");
  const { userId } = await requireUser(c);
  try {
    const result = await cancelWithdrawal(c.env.DB, userId, c.req.param("id"));
    await logAudit(c.env, userId, "withdrawal.cancelled", "withdrawal", c.req.param("id"), {});
    return c.json(result);
  } catch (error) {
    if (error instanceof FinanceError) throw new ApiError(409, "INVALID_STATE", error.message);
    throw error;
  }
});

withdrawals.get("/mine", async (c) => {
  const { userId } = await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, amount, fee, status, destination, created_at FROM withdrawals WHERE user_id = ? ORDER BY created_at DESC LIMIT 50",
    [userId],
  );
  return c.json({ withdrawals: rows });
});

export default withdrawals;
