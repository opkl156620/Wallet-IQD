import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { ApiError, featureDisabled, insufficientFunds, intentExpired, validationError } from "../lib/errors";
import {
  digitsOnly,
  formatWalletNumber,
  isIntentValid,
  isValidWalletNumber,
  parseAmount,
} from "../lib/validate";
import { calculateFee } from "../lib/ledger";
import { isFinancialEnabled, logAudit } from "../lib/index";

const transfers = new Hono<{ Bindings: Env }>();

type FeeRow = { kind: string; fixed_amount: number | null; percent: number | null };

async function transferFee(env: Env, amount: number): Promise<number> {
  const admin = createAdminClient(env);
  const { data } = await admin
    .from("fee_rules")
    .select("kind, fixed_amount, percent")
    .eq("service", "transfer")
    .eq("is_active", true)
    .order("created_at", { ascending: false })
    .limit(1)
    .maybeSingle();
  const row = (data ?? { kind: "zero" }) as FeeRow;
  if (row.kind === "fixed") return row.fixed_amount ?? 0;
  if (row.kind === "percent") return calculateFee({ kind: "percent", percent: row.percent ?? 0 }, amount);
  return 0;
}

transfers.get("/resolve/:walletNumber", async (c) => {
  const { user } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const digits = digitsOnly(c.req.param("walletNumber"));
  if (!isValidWalletNumber(digits)) throw validationError("Invalid wallet number format");
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("wallets")
    .select("wallet_number, profiles!inner(full_name, status, is_activated)")
    .eq("wallet_number", formatWalletNumber(digits))
    .maybeSingle();
  if (!data) return c.json({ found: false });
  const prof = data.profiles as unknown as { full_name: string; status: string; is_activated: boolean };
  if (prof.status !== "verified" || !prof.is_activated) return c.json({ found: false });
  const parts = prof.full_name.trim().split(/\s+/);
  const first = parts[0] ?? "";
  const lastInitial = parts[parts.length - 1]?.[0] ?? "";
  const shortName = parts.length > 1 ? `${first} ${lastInitial}.` : first;
  return c.json({
    found: true,
    wallet_number: data.wallet_number,
    display_name: prof.full_name,
    short_name: shortName,
  });
});

transfers.post("/intent", async (c) => {
  const { user } = await requireUser(c);
  const sender = await requireActivatedProfile(c.env, user.id);
  const body = await c.req.json().catch(() => null);
  const recipientDigits = digitsOnly(String(body?.recipient ?? ""));
  const amount = parseAmount(body?.amount);
  if (!isValidWalletNumber(recipientDigits)) throw validationError("Invalid recipient wallet number");
  if (amount === null) throw validationError("Amount must be a positive whole number of dinars");
  if (recipientDigits === sender.wallet_number?.replace(/\D/g, "")) {
    throw validationError("You cannot send to your own wallet");
  }
  const admin = createAdminClient(c.env);
  const { data: recipient } = await admin
    .from("wallets")
    .select("id, wallet_number")
    .eq("wallet_number", formatWalletNumber(recipientDigits))
    .maybeSingle();
  if (!recipient) throw new ApiError(422, "VALIDATION_ERROR", "Recipient not found");
  const fee = await transferFee(c.env, amount);
  const { data: senderWallet } = await admin
    .from("wallets")
    .select("available")
    .eq("user_id", user.id)
    .maybeSingle();
  if (!senderWallet || amount + fee > senderWallet.available) throw insufficientFunds();

  const { data, error } = await admin.from("transfer_intents").insert({
    sender_id: user.id,
    recipient_wallet_id: recipient.id,
    recipient_number: recipient.wallet_number,
    amount,
    fee,
    status: "pending",
  }).select("id, amount, fee, recipient_number, expires_at").single();
  if (error) throw new Error(error.message);
  return c.json({
    intent_id: data.id,
    recipient_number: data.recipient_number,
    amount: data.amount,
    fee: data.fee,
    total: data.amount + data.fee,
    expected_available_after: senderWallet.available - data.amount - data.fee,
    expires_at: data.expires_at,
  });
});

/**
 * Confirm an intent with a fresh PIN check. Execution is delegated to the
 * `execute_transfer` Postgres function (row locks + idempotency + ledger).
 */
transfers.post("/confirm", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Transfers are not enabled yet");
  const { user } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const body = await c.req.json().catch(() => null);
  const intentId = typeof body?.intent_id === "string" ? body.intent_id : "";
  const pin = typeof body?.pin === "string" ? body.pin : "";
  const idempotencyKey = typeof body?.idempotency_key === "string" ? body.idempotency_key : "";
  if (!intentId || !/^\d{6}$/.test(pin) || !idempotencyKey) {
    throw validationError("intent_id, 6-digit pin, and idempotency_key are required");
  }
  const admin = createAdminClient(c.env);
  const { data: intent } = await admin
    .from("transfer_intents")
    .select("id, sender_id, status, expires_at")
    .eq("id", intentId)
    .maybeSingle();
  if (!intent || intent.sender_id !== user.id) throw new ApiError(404, "NOT_FOUND", "Intent not found");
  if (intent.status !== "pending") throw new ApiError(409, "INVALID_STATE", `Intent is ${intent.status}`);
  if (!isIntentValid(intent.expires_at, Date.now())) throw intentExpired();

  const { data, error } = await admin.rpc("execute_transfer", {
    p_sender_id: user.id,
    p_intent_id: intentId,
    p_pin: pin,
    p_idempotency_key: idempotencyKey,
  });
  if (error) {
    if (error.message.includes("PIN")) throw validationError("Incorrect PIN");
    if (error.message.includes("INSUFFICIENT")) throw insufficientFunds();
    if (error.message.includes("DUPLICATE")) throw new ApiError(409, "DUPLICATE_OPERATION", "This transfer was already executed");
    throw new Error(error.message);
  }
  await logAudit(c.env, user.id, "transfer.confirmed", "transfer", data?.operation_id ?? intentId, {
    idempotency_key: idempotencyKey,
  });
  return c.json(data);
});

transfers.get("/:operationId", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("operations")
    .select("id, kind, status, amount, fee, reference, created_at, completed_at")
    .eq("id", c.req.param("operationId"))
    .eq("actor_id", user.id)
    .maybeSingle();
  if (!data) throw new ApiError(404, "NOT_FOUND", "Operation not found");
  return c.json({ operation: data });
});

export default transfers;
