import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { first, num, run } from "../lib/d1";
import { ApiError, featureDisabled, insufficientFunds, intentExpired, validationError } from "../lib/errors";
import { digitsOnly, formatWalletNumber, isIntentValid, isValidWalletNumber, parseAmount } from "../lib/validate";
import { calculateFee } from "../lib/ledger";
import { executeTransfer, FinanceError } from "../lib/finance";
import { isFinancialEnabled, logAudit } from "../lib/index";
import { newId, nowIso, isoPlusSeconds } from "../lib/password";

const transfers = new Hono<{ Bindings: Env }>();

async function transferFee(env: Env, amount: number): Promise<number> {
  const row = await first<{ kind: string; fixed_amount: number | null; percent: number | null }>(
    env.DB,
    "SELECT kind, fixed_amount, percent FROM fee_rules WHERE service = 'transfer' AND is_active = 1 ORDER BY created_at DESC LIMIT 1",
  );
  if (!row) return 0;
  if (row.kind === "fixed") return Number(row.fixed_amount ?? 0);
  if (row.kind === "percent") return calculateFee({ kind: "percent", percent: Number(row.percent ?? 0) }, amount);
  return 0;
}

transfers.get("/resolve/:walletNumber", async (c) => {
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const digits = digitsOnly(c.req.param("walletNumber") ?? "");
  if (!isValidWalletNumber(digits)) throw validationError("Invalid wallet number format");
  const row = await first<{ wallet_number: string; full_name: string; status: string; is_activated: number }>(
    c.env.DB,
    "SELECT w.wallet_number, u.full_name, u.status, u.is_activated FROM wallets w JOIN users u ON u.id = w.user_id WHERE w.wallet_number = ?",
    [formatWalletNumber(digits)],
  );
  if (!row || row.status !== "verified" || !row.is_activated) return c.json({ found: false });
  const parts = row.full_name.trim().split(/\s+/);
  const firstName = parts[0] ?? "";
  const lastInitial = parts[parts.length - 1]?.[0] ?? "";
  const shortName = parts.length > 1 ? `${firstName} ${lastInitial}.` : firstName;
  return c.json({
    found: true,
    wallet_number: row.wallet_number,
    display_name: row.full_name,
    short_name: shortName,
  });
});

transfers.post("/intent", async (c) => {
  const { userId } = await requireUser(c);
  const sender = await requireActivatedProfile(c.env, userId);
  const body = await c.req.json().catch(() => null);
  const recipientDigits = digitsOnly(String(body?.recipient ?? ""));
  const amount = parseAmount(body?.amount);
  if (!isValidWalletNumber(recipientDigits)) throw validationError("Invalid recipient wallet number");
  if (amount === null) throw validationError("Amount must be a positive whole number of dinars");
  if (sender.wallet_number && recipientDigits === sender.wallet_number.replace(/\D/g, "")) {
    throw validationError("You cannot send to your own wallet");
  }
  const recipient = await first<{ id: string; wallet_number: string }>(
    c.env.DB, "SELECT id, wallet_number FROM wallets WHERE wallet_number = ?", [formatWalletNumber(recipientDigits)],
  );
  if (!recipient) throw new ApiError(422, "VALIDATION_ERROR", "Recipient not found");
  const fee = await transferFee(c.env, amount);
  const senderWallet = await first<{ available: number }>(c.env.DB, "SELECT available FROM wallets WHERE user_id = ?", [userId]);
  if (!senderWallet || amount + fee > senderWallet.available) throw insufficientFunds();
  const id = newId();
  await run(
    c.env.DB,
    "INSERT INTO transfer_intents (id, sender_id, recipient_wallet_id, recipient_number, amount, fee, status, expires_at, created_at) VALUES (?, ?, ?, ?, ?, ?, 'pending', ?, ?)",
    [id, userId, recipient.id, recipient.wallet_number, amount, fee, isoPlusSeconds(120), nowIso()],
  );
  return c.json({
    intent_id: id,
    recipient_number: recipient.wallet_number,
    amount,
    fee,
    total: amount + fee,
    expected_available_after: senderWallet.available - amount - fee,
    expires_at: isoPlusSeconds(120),
  });
});

transfers.post("/confirm", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Transfers are not enabled yet");
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const body = await c.req.json().catch(() => null);
  const intentId = typeof body?.intent_id === "string" ? body.intent_id : "";
  const pin = typeof body?.pin === "string" ? body.pin : "";
  const idempotencyKey = typeof body?.idempotency_key === "string" ? body.idempotency_key : "";
  if (!intentId || !/^\d{6}$/.test(pin) || !idempotencyKey) {
    throw validationError("intent_id, 6-digit pin, and idempotency_key are required");
  }
  const intent = await first<{ id: string; sender_id: string; status: string; expires_at: string }>(
    c.env.DB, "SELECT * FROM transfer_intents WHERE id = ?", [intentId],
  );
  if (!intent || intent.sender_id !== userId) throw new ApiError(404, "NOT_FOUND", "Intent not found");
  if (intent.status !== "pending") throw new ApiError(409, "INVALID_STATE", `Intent is ${intent.status}`);
  if (!isIntentValid(intent.expires_at, Date.now())) throw intentExpired();
  try {
    const result = await executeTransfer(c.env.DB, { senderId: userId, intentId, pin, idempotencyKey });
    await logAudit(c.env, userId, "transfer.confirmed", "transfer", result.operation_id, { idempotency_key: idempotencyKey });
    return c.json(result);
  } catch (error) {
    if (error instanceof FinanceError) {
      if (error.code === "PIN") throw validationError("Incorrect PIN");
      if (error.code === "INSUFFICIENT") throw insufficientFunds();
      if (error.code === "DUPLICATE") throw new ApiError(409, "DUPLICATE_OPERATION", "This transfer was already executed");
      if (error.code === "EXPIRED") throw intentExpired();
      if (error.code === "NOT_FOUND") throw new ApiError(404, "NOT_FOUND", error.message);
      throw new ApiError(409, "INVALID_STATE", error.message);
    }
    throw error;
  }
});

transfers.get("/:operationId", async (c) => {
  const { userId } = await requireUser(c);
  const op = await first<Record<string, unknown>>(
    c.env.DB,
    "SELECT id, kind, status, amount, fee, reference, created_at, completed_at FROM operations WHERE id = ? AND actor_id = ?",
    [c.req.param("operationId"), userId],
  );
  if (!op) throw new ApiError(404, "NOT_FOUND", "Operation not found");
  return c.json({ operation: op });
});

export default transfers;
export { num };
