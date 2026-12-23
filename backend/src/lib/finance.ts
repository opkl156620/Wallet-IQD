/**
 * Financial engine on D1 (SQLite). Every mutation runs inside a single
 * D1 batch (one SQLite transaction) so partial writes are impossible.
 * Double-entry ledger, idempotency keys and available-only checks are
 * enforced here — the Worker routes never touch balances directly.
 */
import { first, num, query, run, stmt } from "./d1";
import { calculateFee, type FeeRule } from "./ledger";
import { hashSecret, newId, nowIso, verifySecret } from "./password";
import { ApiError } from "./errors";

export class FinanceError extends Error {
  constructor(public code: "PIN" | "INSUFFICIENT" | "DUPLICATE" | "EXPIRED" | "STATE" | "NOT_FOUND" | "DESTINATION", message: string) {
    super(message);
  }
}

export async function nextWalletNumber(db: D1Database): Promise<string> {
  const row = await first<{ value: number }>(
    db,
    `INSERT INTO counters (name, value) VALUES ('wallet_number', 100000000001)
     ON CONFLICT(name) DO UPDATE SET value = value + 1 RETURNING value`,
  );
  const digits = String(row?.value ?? 100000000001).padStart(12, "0");
  return `WLT-${digits.slice(0, 4)}-${digits.slice(4, 8)}-${digits.slice(8, 12)}`;
}

export async function issueWallet(db: D1Database, userId: string): Promise<{ wallet_number: string; existing: boolean }> {
  const existing = await first<{ wallet_number: string }>(db, "SELECT wallet_number FROM users WHERE id = ?", [userId]);
  if (existing?.wallet_number) return { wallet_number: existing.wallet_number, existing: true };
  const number = await nextWalletNumber(db);
  const walletId = newId();
  await batch_(db, [
    stmt(db, "INSERT INTO wallets (id, user_id, wallet_number, available, reserved, currency, updated_at) VALUES (?, ?, ?, 0, 0, 'IQD', ?)", [walletId, userId, number, nowIso()]),
    stmt(db, "UPDATE users SET wallet_number = ? WHERE id = ?", [number, userId]),
  ]);
  return { wallet_number: number, existing: false };
}

export async function setPin(db: D1Database, userId: string, pin: string): Promise<void> {
  if (!/^\d{6}$/.test(pin)) throw new FinanceError("STATE", "PIN must be exactly 6 digits");
  const hash = await hashSecret(pin);
  await run(db, "UPDATE users SET pin_hash = ? WHERE id = ?", [hash, userId]);
}

export async function completeActivation(
  db: D1Database,
  userId: string,
  deviceId: string,
  biometricEnabled: boolean,
): Promise<void> {
  const user = await first<{ status: string; wallet_number: string | null; pin_hash: string | null }>(
    db,
    "SELECT status, wallet_number, pin_hash FROM users WHERE id = ?",
    [userId],
  );
  if (!user || user.status !== "verified" || !user.wallet_number || !user.pin_hash) {
    throw new FinanceError("STATE", "Activation prerequisites are not met");
  }
  await run(
    db,
    "UPDATE users SET is_activated = 1, device_id = ?, biometric_enabled = ? WHERE id = ?",
    [deviceId, biometricEnabled ? 1 : 0, userId],
  );
}

async function feeFor(db: D1Database, service: string, amount: number): Promise<number> {
  const row = await first<{ kind: string; fixed_amount: number | null; percent: number | null }>(
    db,
    "SELECT kind, fixed_amount, percent FROM fee_rules WHERE service = ? AND is_active = 1 ORDER BY created_at DESC LIMIT 1",
    [service],
  );
  if (!row) return 0;
  const rule: FeeRule =
    row.kind === "fixed" ? { kind: "fixed", amount: Number(row.fixed_amount ?? 0) }
    : row.kind === "percent" ? { kind: "percent", percent: Number(row.percent ?? 0) }
    : { kind: "zero" };
  return calculateFee(rule, amount);
}

export async function executeTransfer(
  db: D1Database,
  args: { senderId: string; intentId: string; pin: string; idempotencyKey: string },
): Promise<{ operation_id: string; reference: string; status: string; duplicate: boolean }> {
  const existing = await first<{ id: string; reference: string; status: string }>(
    db, "SELECT id, reference, status FROM operations WHERE idempotency_key = ?", [args.idempotencyKey],
  );
  if (existing) return { operation_id: existing.id, reference: existing.reference, status: existing.status, duplicate: true };

  const intent = await first<{ id: string; sender_id: string; recipient_wallet_id: string; amount: number; fee: number; status: string; expires_at: string }>(
    db, "SELECT * FROM transfer_intents WHERE id = ?", [args.intentId],
  );
  if (!intent || intent.sender_id !== args.senderId) throw new FinanceError("NOT_FOUND", "Intent not found");
  if (intent.status !== "pending") throw new FinanceError("STATE", `Intent is ${intent.status}`);
  if (Date.parse(intent.expires_at) <= Date.now()) throw new FinanceError("EXPIRED", "Intent expired");

  const user = await first<{ pin_hash: string | null }>(db, "SELECT pin_hash FROM users WHERE id = ?", [args.senderId]);
  if (!user?.pin_hash || !(await verifySecret(args.pin, user.pin_hash))) throw new FinanceError("PIN", "PIN incorrect");

  const sender = await first<{ id: string; available: number }>(db, "SELECT id, available FROM wallets WHERE user_id = ?", [args.senderId]);
  const recipient = await first<{ id: string; user_id: string }>(db, "SELECT id, user_id FROM wallets WHERE id = ?", [intent.recipient_wallet_id]);
  if (!sender || !recipient) throw new FinanceError("NOT_FOUND", "Wallet not found");
  if (sender.available < intent.amount + intent.fee) throw new FinanceError("INSUFFICIENT", "Insufficient available balance");

  const opId = newId();
  const reference = "TRX-" + args.idempotencyKey.slice(0, 12).toUpperCase().replace(/[^A-Z0-9]/g, "X").padEnd(10, "0");
  await batch_(db, [
    stmt(db, "UPDATE wallets SET available = available - ?, updated_at = ? WHERE id = ?", [intent.amount + intent.fee, nowIso(), sender.id]),
    stmt(db, "UPDATE wallets SET available = available + ?, updated_at = ? WHERE id = ?", [intent.amount, nowIso(), recipient.id]),
    stmt(db, "INSERT INTO operations (id, kind, actor_id, status, amount, fee, reference, idempotency_key, payload, created_at, completed_at) VALUES (?, 'transfer', ?, 'completed', ?, ?, ?, ?, '{}', ?, ?)",
      [opId, args.senderId, intent.amount, intent.fee, reference, args.idempotencyKey, nowIso(), nowIso()]),
    stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, wallet_id, user_id, debit, credit, kind, created_at) VALUES (?, ?, 'wallet', ?, ?, ?, 0, 'transfer_out', ?)",
      [newId(), opId, sender.id, args.senderId, intent.amount + intent.fee, nowIso()]),
    stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, wallet_id, user_id, debit, credit, kind, created_at) VALUES (?, ?, 'wallet', ?, ?, 0, ?, 'transfer_in', ?)",
      [newId(), opId, recipient.id, recipient.user_id, intent.amount, nowIso()]),
    ...(intent.fee > 0 ? [stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, debit, credit, kind, created_at) VALUES (?, ?, 'platform_fees', 0, ?, 'transfer_fee', ?)", [newId(), opId, intent.fee, nowIso()])] : []),
    stmt(db, "UPDATE transfer_intents SET status = 'confirmed' WHERE id = ?", [args.intentId]),
  ]);
  return { operation_id: opId, reference, status: "completed", duplicate: false };
}

export async function approveDeposit(db: D1Database, depositId: string): Promise<{ operation_id: string }> {
  const deposit = await first<{ id: string; user_id: string; amount: number; status: string }>(
    db, "SELECT * FROM deposits WHERE id = ?", [depositId],
  );
  if (!deposit || deposit.status !== "pending_review") throw new FinanceError("STATE", "Deposit is not pending review");
  const idem = `deposit:${depositId}`;
  const existing = await first<{ id: string }>(db, "SELECT id FROM operations WHERE idempotency_key = ?", [idem]);
  if (existing) throw new FinanceError("DUPLICATE", "Deposit already approved");
  const wallet = await first<{ id: string }>(db, "SELECT id FROM wallets WHERE user_id = ?", [deposit.user_id]);
  if (!wallet) throw new FinanceError("NOT_FOUND", "Wallet not found");
  const opId = newId();
  const reference = "DEP-" + depositId.slice(0, 8).toUpperCase();
  await batch_(db, [
    stmt(db, "UPDATE wallets SET available = available + ?, updated_at = ? WHERE id = ?", [deposit.amount, nowIso(), wallet.id]),
    stmt(db, "INSERT INTO operations (id, kind, actor_id, status, amount, fee, reference, idempotency_key, payload, created_at, completed_at) VALUES (?, 'deposit', ?, 'completed', ?, 0, ?, ?, '{}', ?, ?)",
      [opId, deposit.user_id, deposit.amount, reference, idem, nowIso(), nowIso()]),
    stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, debit, credit, kind, created_at) VALUES (?, ?, 'platform_clearing', ?, 0, 'deposit_in', ?)", [newId(), opId, deposit.amount, nowIso()]),
    stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, wallet_id, user_id, debit, credit, kind, created_at) VALUES (?, ?, 'wallet', ?, ?, 0, ?, 'deposit_credit', ?)",
      [newId(), opId, wallet.id, deposit.user_id, deposit.amount, nowIso()]),
    stmt(db, "UPDATE deposits SET status = 'approved', reviewed_at = ? WHERE id = ?", [nowIso(), depositId]),
  ]);
  return { operation_id: opId };
}

export async function createWithdrawal(
  db: D1Database,
  args: { userId: string; channelId: string; destination: string; amount: number; pin: string; idempotencyKey: string },
): Promise<{ withdrawal_id: string; operation_id: string; status: string; fee: number }> {
  const existing = await first<{ id: string }>(db, "SELECT id FROM operations WHERE idempotency_key = ?", [args.idempotencyKey]);
  if (existing) throw new FinanceError("DUPLICATE", "Withdrawal already created");
  const dest = await first<{ id: string }>(
    db, "SELECT id FROM withdrawal_destinations WHERE user_id = ? AND channel_id = ? AND destination = ? AND verified = 1",
    [args.userId, args.channelId, args.destination],
  );
  if (!dest) throw new FinanceError("DESTINATION", "Withdrawal destination is not verified");
  const user = await first<{ pin_hash: string | null }>(db, "SELECT pin_hash FROM users WHERE id = ?", [args.userId]);
  if (!user?.pin_hash || !(await verifySecret(args.pin, user.pin_hash))) throw new FinanceError("PIN", "PIN incorrect");
  const fee = await feeFor(db, "withdrawal", args.amount);
  const wallet = await first<{ id: string; available: number }>(db, "SELECT id, available FROM wallets WHERE user_id = ?", [args.userId]);
  if (!wallet || wallet.available < args.amount + fee) throw new FinanceError("INSUFFICIENT", "Insufficient available balance");
  const opId = newId();
  const withdrawalId = newId();
  await batch_(db, [
    stmt(db, "UPDATE wallets SET available = available - ?, reserved = reserved + ?, updated_at = ? WHERE id = ?", [args.amount + fee, args.amount + fee, nowIso(), wallet.id]),
    stmt(db, "INSERT INTO operations (id, kind, actor_id, status, amount, fee, reference, idempotency_key, payload, created_at) VALUES (?, 'withdrawal', ?, 'pending', ?, ?, ?, ?, '{}', ?)",
      [opId, args.userId, args.amount, fee, "WDR-" + args.idempotencyKey.slice(0, 8).toUpperCase(), args.idempotencyKey, nowIso()]),
    stmt(db, "INSERT INTO withdrawals (id, user_id, channel_id, destination, amount, fee, status, idempotency_key, operation_id, created_at) VALUES (?, ?, ?, ?, ?, ?, 'held', ?, ?, ?)",
      [withdrawalId, args.userId, args.channelId, args.destination, args.amount, fee, args.idempotencyKey, opId, nowIso()]),
  ]);
  return { withdrawal_id: withdrawalId, operation_id: opId, status: "held", fee };
}

export async function cancelWithdrawal(db: D1Database, userId: string, withdrawalId: string): Promise<{ status: string }> {
  const w = await first<{ id: string; user_id: string; amount: number; fee: number; status: string; operation_id: string | null }>(
    db, "SELECT * FROM withdrawals WHERE id = ? AND user_id = ?", [withdrawalId, userId],
  );
  if (!w) throw new FinanceError("NOT_FOUND", "Withdrawal not found");
  if (w.status !== "held") throw new FinanceError("STATE", "Only held withdrawals can be cancelled");
  const wallet = await first<{ id: string }>(db, "SELECT id FROM wallets WHERE user_id = ?", [userId]);
  if (!wallet) throw new FinanceError("NOT_FOUND", "Wallet not found");
  await batch_(db, [
    stmt(db, "UPDATE wallets SET available = available + ?, reserved = reserved - ?, updated_at = ? WHERE id = ?", [w.amount + w.fee, w.amount + w.fee, nowIso(), wallet.id]),
    stmt(db, "UPDATE withdrawals SET status = 'cancelled' WHERE id = ?", [withdrawalId]),
    ...(w.operation_id ? [stmt(db, "UPDATE operations SET status = 'cancelled' WHERE id = ?", [w.operation_id])] : []),
  ]);
  return { status: "cancelled" };
}

export async function startWithdrawalPayout(db: D1Database, withdrawalId: string): Promise<void> {
  const res = await run(db, "UPDATE withdrawals SET status = 'payout_in_progress' WHERE id = ? AND status = 'held'", [withdrawalId]);
  if (!res.success || (res.meta?.changes ?? 0) === 0) throw new FinanceError("STATE", "Withdrawal is not held");
}

export async function settleWithdrawal(db: D1Database, withdrawalId: string, outcome: "success" | "failed"): Promise<void> {
  const w = await first<{ id: string; user_id: string; amount: number; fee: number; status: string; operation_id: string | null }>(
    db, "SELECT * FROM withdrawals WHERE id = ?", [withdrawalId],
  );
  if (!w || w.status !== "payout_in_progress") throw new FinanceError("STATE", "Withdrawal is not in payout");
  const wallet = await first<{ id: string }>(db, "SELECT id FROM wallets WHERE user_id = ?", [w.user_id]);
  if (!wallet) throw new FinanceError("NOT_FOUND", "Wallet not found");
  if (outcome === "success") {
    await batch_(db, [
      stmt(db, "UPDATE wallets SET reserved = reserved - ?, updated_at = ? WHERE id = ?", [w.amount + w.fee, nowIso(), wallet.id]),
      ...(w.operation_id ? [
        stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, wallet_id, user_id, debit, credit, kind, created_at) VALUES (?, ?, 'wallet', ?, ?, ?, 0, 'withdrawal_settle', ?)", [newId(), w.operation_id, wallet.id, w.user_id, w.amount + w.fee, nowIso()]),
        stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, debit, credit, kind, created_at) VALUES (?, ?, 'platform_clearing', 0, ?, 'withdrawal_payout', ?)", [newId(), w.operation_id, w.amount + w.fee, nowIso()]),
        stmt(db, "UPDATE operations SET status = 'completed', completed_at = ? WHERE id = ?", [nowIso(), w.operation_id]),
      ] : []),
      stmt(db, "UPDATE withdrawals SET status = 'settled', settled_at = ? WHERE id = ?", [nowIso(), withdrawalId]),
    ]);
  } else {
    await batch_(db, [
      stmt(db, "UPDATE wallets SET available = available + ?, reserved = reserved - ?, updated_at = ? WHERE id = ?", [w.amount + w.fee, w.amount + w.fee, nowIso(), wallet.id]),
      stmt(db, "UPDATE withdrawals SET status = 'failed_released', settled_at = ? WHERE id = ?", [nowIso(), withdrawalId]),
      ...(w.operation_id ? [stmt(db, "UPDATE operations SET status = 'failed' WHERE id = ?", [w.operation_id])] : []),
    ]);
  }
}

export async function payOrder(
  db: D1Database,
  args: { userId: string; offerId: string; pin: string; idempotencyKey: string; fields: Record<string, unknown> },
): Promise<{ order_id: string; operation_id: string; status: string; delivered: Array<{ code_id: string; code: string }> }> {
  const existing = await first<{ id: string }>(db, "SELECT id FROM operations WHERE idempotency_key = ?", [args.idempotencyKey]);
  if (existing) throw new FinanceError("DUPLICATE", "Order already paid");
  const offer = await first<{ id: string; user_id: string; product_id: string; quantity: number; total: number; expires_at: string; status: string }>(
    db, "SELECT * FROM price_offers WHERE id = ? AND user_id = ?", [args.offerId, args.userId],
  );
  if (!offer || offer.status !== "open") throw new FinanceError("STATE", "Offer is not open");
  if (Date.parse(offer.expires_at) <= Date.now()) throw new FinanceError("EXPIRED", "Offer expired");
  const user = await first<{ pin_hash: string | null }>(db, "SELECT pin_hash FROM users WHERE id = ?", [args.userId]);
  if (!user?.pin_hash || !(await verifySecret(args.pin, user.pin_hash))) throw new FinanceError("PIN", "PIN incorrect");
  const product = await first<{ id: string; type: string }>(db, "SELECT id, type FROM products WHERE id = ?", [offer.product_id]);
  const wallet = await first<{ id: string; available: number }>(db, "SELECT id, available FROM wallets WHERE user_id = ?", [args.userId]);
  if (!wallet || wallet.available < offer.total) throw new FinanceError("INSUFFICIENT", "Insufficient available balance");

  const opId = newId();
  const orderId = newId();
  const itemId = newId();
  const delivered: Array<{ code_id: string; code: string }> = [];
  const statements = [
    stmt(db, "UPDATE wallets SET available = available - ?, updated_at = ? WHERE id = ?", [offer.total, nowIso(), wallet.id]),
    stmt(db, "INSERT INTO operations (id, kind, actor_id, status, amount, fee, reference, idempotency_key, payload, created_at, completed_at) VALUES (?, 'order', ?, 'completed', ?, 0, ?, ?, '{}', ?, ?)",
      [opId, args.userId, offer.total, "ORD-" + args.idempotencyKey.slice(0, 8).toUpperCase(), args.idempotencyKey, nowIso(), nowIso()]),
    stmt(db, "INSERT INTO orders (id, user_id, offer_id, total, status, idempotency_key, created_at) VALUES (?, ?, ?, ?, 'paid', ?, ?)",
      [orderId, args.userId, offer.id, offer.total, args.idempotencyKey, nowIso()]),
    stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, wallet_id, user_id, debit, credit, kind, created_at) VALUES (?, ?, 'wallet', ?, ?, ?, 0, 'order_purchase', ?)",
      [newId(), opId, wallet.id, args.userId, offer.total, nowIso()]),
    stmt(db, "INSERT INTO ledger_entries (id, operation_id, account_type, debit, credit, kind, created_at) VALUES (?, ?, 'platform_clearing', 0, ?, 'order_purchase', ?)",
      [newId(), opId, offer.total, nowIso()]),
    stmt(db, "INSERT INTO order_items (id, order_id, product_id, quantity, status, fields, created_at) VALUES (?, ?, ?, ?, 'pending', ?, ?)",
      [itemId, orderId, offer.product_id, offer.quantity, JSON.stringify(args.fields), nowIso()]),
    stmt(db, "UPDATE price_offers SET status = 'paid' WHERE id = ?", [offer.id]),
  ];
  if (product?.type === "code") {
    const codes = await query<{ id: string; code: string }>(
      db, "SELECT id, code FROM product_codes WHERE product_id = ? AND status = 'available' ORDER BY created_at ASC LIMIT ?", [offer.product_id, offer.quantity],
    );
    for (const code of codes) {
      delivered.push({ code_id: code.id, code: code.code });
      statements.push(
        stmt(db, "UPDATE product_codes SET status = 'delivered' WHERE id = ? AND status = 'available'", [code.id]),
        stmt(db, "UPDATE order_items SET status = 'delivered', code_id = ?, delivered_at = ? WHERE id = ?", [code.id, nowIso(), itemId]),
      );
    }
    if (delivered.length === offer.quantity) {
      statements.push(stmt(db, "UPDATE orders SET status = 'fulfilled' WHERE id = ?", [orderId]));
    }
  }
  await batch_(db, statements);
  return { order_id: orderId, operation_id: opId, status: delivered.length === offer.quantity ? "fulfilled" : "paid", delivered };
}

async function batch_(db: D1Database, statements: D1PreparedStatement[]): Promise<D1Result[]> {
  return db.batch(statements);
}

export { num, query };
export type { ApiError };
