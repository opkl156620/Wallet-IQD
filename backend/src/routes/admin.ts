import { Hono, type Context } from "hono";
import type { Env } from "../env";
import { requireOwner } from "../lib/auth";
import { first, num, query, run, bool } from "../lib/d1";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { approveDeposit, issueWallet, settleWithdrawal, startWithdrawalPayout, FinanceError } from "../lib/finance";
import { isFinancialEnabled, logAudit } from "../lib/index";
import { newId, nowIso } from "../lib/password";

const admin = new Hono<{ Bindings: Env }>();

admin.use("*", async (c, next) => {
  await requireOwner(c);
  await next();
});

admin.get("/dashboard", async (c) => {
  const walletRows = await query<Record<string, unknown>>(c.env.DB, "SELECT available, reserved FROM wallets");
  const totalAvailable = walletRows.reduce((s, w) => s + num(w.available), 0);
  const totalReserved = walletRows.reduce((s, w) => s + num(w.reserved), 0);
  const count = async (sql: string) => Number((await first<{ n: number }>(c.env.DB, sql))?.n ?? 0);
  const entries = await query<Record<string, unknown>>(c.env.DB, "SELECT debit, credit FROM ledger_entries");
  const debitSum = entries.reduce((s, e) => s + num(e.debit), 0);
  const creditSum = entries.reduce((s, e) => s + num(e.credit), 0);
  return c.json({
    financial_enabled: isFinancialEnabled(c.env),
    wallets: { count: walletRows.length, total_available: totalAvailable, total_reserved: totalReserved },
    queues: {
      pending_kyc: await count("SELECT COUNT(*) AS n FROM kyc_requests WHERE status = 'pending'"),
      pending_deposits: await count("SELECT COUNT(*) AS n FROM deposits WHERE status = 'pending_review'"),
      pending_withdrawals: await count("SELECT COUNT(*) AS n FROM withdrawals WHERE status IN ('held', 'payout_in_progress')"),
    },
    completed_operations: await count("SELECT COUNT(*) AS n FROM operations WHERE status = 'completed'"),
    ledger_balanced: debitSum === creditSum,
    ledger_debits: debitSum,
    ledger_credits: creditSum,
  });
});

// ---- KYC ----
admin.get("/kyc/queue", async (c) => {
  const rows = await query(
    c.env.DB,
    "SELECT k.id, k.user_id, k.status, k.submitted_at, k.created_at, u.email, u.full_name FROM kyc_requests k JOIN users u ON u.id = k.user_id WHERE k.status IN ('pending', 'under_review') ORDER BY k.created_at",
  );
  return c.json({ requests: rows.map((r) => ({ ...r, profiles: { email: r.email, full_name: r.full_name } })) });
});

admin.get("/kyc/:id", async (c) => {
  const request = await first<Record<string, unknown>>(c.env.DB, "SELECT * FROM kyc_requests WHERE id = ?", [c.req.param("id")]);
  if (!request) throw new ApiError(404, "NOT_FOUND", "KYC request not found");
  const docs = await query(c.env.DB, "SELECT id, kind, mime_type, created_at FROM kyc_documents WHERE user_id = ?", [String(request.user_id)]);
  return c.json({ request, documents: docs });
});

/** Owner-only streaming of a private R2 KYC image (never a public URL). */
admin.get("/kyc/:id/documents/:docId/file", async (c) => {
  const doc = await first<{ storage_path: string; mime_type: string }>(
    c.env.DB, "SELECT storage_path, mime_type FROM kyc_documents WHERE id = ?", [c.req.param("docId")],
  );
  if (!doc) throw new ApiError(404, "NOT_FOUND", "Document not found");
  if (!c.env.FILES) throw new ApiError(404, "NOT_FOUND", "Document storage is not configured");
  const object = await c.env.FILES.get(doc.storage_path);
  if (!object) throw new ApiError(404, "NOT_FOUND", "File not found");
  return new Response(object.body, {
    headers: { "Content-Type": doc.mime_type, "Cache-Control": "private, no-store" },
  });
});

async function reviewKyc(c: Context<{ Bindings: Env }>, decision: "approve" | "reject" | "request_correction") {
  const body = await c.req.json().catch(() => null);
  const requestId = c.req.param("id") ?? "";
  const reason = typeof body?.reason === "string" ? body.reason.trim() : "";
  if (decision !== "approve" && !reason) throw validationError("A reason is required");
  const request = await first<{ id: string; user_id: string; status: string }>(c.env.DB, "SELECT * FROM kyc_requests WHERE id = ?", [requestId]);
  if (!request || request.status !== "pending") throw new ApiError(409, "INVALID_STATE", "Request is not pending");
  const newStatus = decision === "approve" ? "approved" : decision === "reject" ? "rejected" : "correction_requested";
  await run(
    c.env.DB,
    "UPDATE kyc_requests SET status = ?, reviewed_at = ?, reviewed_by = ?, rejection_reason = ? WHERE id = ?",
    [newStatus, nowIso(), c.env.OWNER_EMAIL, reason || null, requestId],
  );
  await logAudit(c.env, null, `kyc.${decision}`, "kyc_request", requestId, { reason });
  if (decision === "approve") {
    await issueWallet(c.env.DB, request.user_id);
    await run(c.env.DB, "UPDATE users SET status = 'verified', updated_at = ? WHERE id = ?", [nowIso(), request.user_id]);
  } else if (decision === "reject") {
    await run(c.env.DB, "UPDATE users SET status = 'rejected', updated_at = ? WHERE id = ?", [nowIso(), request.user_id]);
  }
  return c.json({ ok: true, status: newStatus });
}

admin.post("/kyc/:id/approve", (c) => reviewKyc(c, "approve"));
admin.post("/kyc/:id/reject", (c) => reviewKyc(c, "reject"));
admin.post("/kyc/:id/request-correction", (c) => reviewKyc(c, "request_correction"));

// ---- Deposits ----
admin.get("/deposits/queue", async (c) => {
  const rows = await query(
    c.env.DB,
    "SELECT d.id, d.user_id, d.amount, d.status, d.reference, d.proof_path, d.created_at, u.email, u.full_name FROM deposits d JOIN users u ON u.id = d.user_id WHERE d.status = 'pending_review' ORDER BY d.created_at",
  );
  return c.json({ deposits: rows.map((r) => ({ ...r, profiles: { email: r.email, full_name: r.full_name } })) });
});

admin.get("/deposits/:id/proof", async (c) => {
  const deposit = await first<{ proof_path: string | null }>(c.env.DB, "SELECT proof_path FROM deposits WHERE id = ?", [c.req.param("id")]);
  if (!deposit?.proof_path) throw new ApiError(404, "NOT_FOUND", "Proof not found");
  if (!c.env.FILES) throw new ApiError(404, "NOT_FOUND", "Document storage is not configured");
  const object = await c.env.FILES.get(deposit.proof_path);
  if (!object) throw new ApiError(404, "NOT_FOUND", "Proof file not found");
  return new Response(object.body, { headers: { "Content-Type": "image/jpeg", "Cache-Control": "private, no-store" } });
});

async function reviewDeposit(c: Context<{ Bindings: Env }>, decision: "approve" | "reject") {
  if (decision === "approve" && !isFinancialEnabled(c.env)) throw featureDisabled("Deposits are not enabled yet");
  const body = await c.req.json().catch(() => null);
  const reason = typeof body?.reason === "string" ? body.reason.trim() : "";
  const deposit = await first<{ id: string; user_id: string; amount: number; status: string }>(c.env.DB, "SELECT * FROM deposits WHERE id = ?", [c.req.param("id")]);
  if (!deposit || deposit.status !== "pending_review") throw new ApiError(409, "INVALID_STATE", "Deposit is not pending review");
  if (decision === "approve") {
    try {
      await approveDeposit(c.env.DB, deposit.id);
    } catch (error) {
      if (error instanceof FinanceError) throw new ApiError(409, "INVALID_STATE", error.message);
      throw error;
    }
    await run(c.env.DB, "UPDATE deposits SET reviewed_at = ?, reviewed_by = ? WHERE id = ?", [nowIso(), c.env.OWNER_EMAIL, deposit.id]);
  } else {
    await run(
      c.env.DB,
      "UPDATE deposits SET status = 'rejected', reviewed_at = ?, reviewed_by = ?, rejection_reason = ? WHERE id = ?",
      [nowIso(), c.env.OWNER_EMAIL, reason || null, deposit.id],
    );
  }
  await logAudit(c.env, null, `deposit.${decision}`, "deposit", deposit.id, { reason });
  return c.json({ ok: true, status: decision === "approve" ? "approved" : "rejected" });
}

admin.post("/deposits/:id/approve", (c) => reviewDeposit(c, "approve"));
admin.post("/deposits/:id/reject", (c) => reviewDeposit(c, "reject"));

// ---- Withdrawals ----
admin.get("/withdrawals/queue", async (c) => {
  const rows = await query(
    c.env.DB,
    "SELECT w.id, w.user_id, w.amount, w.fee, w.destination, w.status, w.created_at, u.email, u.full_name FROM withdrawals w JOIN users u ON u.id = w.user_id WHERE w.status IN ('held', 'payout_in_progress') ORDER BY w.created_at",
  );
  return c.json({ withdrawals: rows.map((r) => ({ ...r, profiles: { email: r.email, full_name: r.full_name } })) });
});

admin.post("/withdrawals/:id/start-payout", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Withdrawals are not enabled yet");
  try {
    await startWithdrawalPayout(c.env.DB, c.req.param("id"));
  } catch (error) {
    if (error instanceof FinanceError) throw new ApiError(409, "INVALID_STATE", error.message);
    throw error;
  }
  await logAudit(c.env, null, "withdrawal.payout_started", "withdrawal", c.req.param("id"), {});
  return c.json({ ok: true, status: "payout_in_progress" });
});

admin.post("/withdrawals/:id/settle", async (c) => {
  const body = await c.req.json().catch(() => null);
  if (body?.outcome !== "success" && body?.outcome !== "failed") throw validationError("outcome must be success or failed");
  try {
    await settleWithdrawal(c.env.DB, c.req.param("id"), body.outcome);
  } catch (error) {
    if (error instanceof FinanceError) throw new ApiError(409, "INVALID_STATE", error.message);
    throw error;
  }
  await logAudit(c.env, null, `withdrawal.settle_${body.outcome}`, "withdrawal", c.req.param("id"), {});
  return c.json({ ok: true, status: body.outcome === "success" ? "settled" : "failed_released" });
});

// ---- Products / channels / fees ----
admin.get("/products", async (c) => {
  return c.json({ products: await query(c.env.DB, "SELECT * FROM products ORDER BY sort_order") });
});

admin.post("/products", async (c) => {
  const body = await c.req.json().catch(() => null);
  if (!body?.title_ar || !body?.title_en || typeof body?.price !== "number" || body.price <= 0) {
    throw validationError("title_ar, title_en and a positive price are required");
  }
  const id = newId();
  await run(
    c.env.DB,
    "INSERT INTO products (id, title_ar, title_en, type, price, currency, category, description_ar, description_en, max_per_order, is_active, sort_order, created_at) VALUES (?, ?, ?, ?, ?, 'IQD', ?, ?, ?, ?, ?, 0, ?)",
    [id, body.title_ar, body.title_en, body.type === "manual_service" ? "manual_service" : "code", body.price, body.category ?? null, body.description_ar ?? null, body.description_en ?? null, body.max_per_order ?? null, body.is_active !== false ? 1 : 0, nowIso()],
  );
  await logAudit(c.env, null, "product.created", "product", id, {});
  return c.json({ product: { id } });
});

admin.patch("/products/:id", async (c) => {
  const body = await c.req.json().catch(() => null);
  const sets: string[] = [];
  const params: unknown[] = [];
  if (typeof body?.title_ar === "string") { sets.push("title_ar = ?"); params.push(body.title_ar); }
  if (typeof body?.title_en === "string") { sets.push("title_en = ?"); params.push(body.title_en); }
  if (typeof body?.price === "number" && body.price > 0) { sets.push("price = ?"); params.push(body.price); }
  if (typeof body?.is_active === "boolean") { sets.push("is_active = ?"); params.push(body.is_active ? 1 : 0); }
  if (typeof body?.max_per_order === "number") { sets.push("max_per_order = ?"); params.push(body.max_per_order); }
  if (!sets.length) throw validationError("Nothing to update");
  params.push(c.req.param("id"));
  await run(c.env.DB, `UPDATE products SET ${sets.join(", ")} WHERE id = ?`, params);
  await logAudit(c.env, null, "product.updated", "product", c.req.param("id"), {});
  return c.json({ ok: true });
});

admin.get("/channels", async (c) => {
  return c.json({ channels: await query(c.env.DB, "SELECT * FROM channels ORDER BY sort_order") });
});

admin.patch("/channels/:id", async (c) => {
  const body = await c.req.json().catch(() => null);
  const sets: string[] = [];
  const params: unknown[] = [];
  if (typeof body?.is_enabled === "boolean") { sets.push("is_enabled = ?"); params.push(body.is_enabled ? 1 : 0); }
  if (typeof body?.min_amount === "number") { sets.push("min_amount = ?"); params.push(body.min_amount); }
  if (typeof body?.max_amount === "number") { sets.push("max_amount = ?"); params.push(body.max_amount); }
  if (typeof body?.instructions === "string") { sets.push("instructions = ?"); params.push(body.instructions); }
  if (!sets.length) throw validationError("Nothing to update");
  params.push(c.req.param("id"));
  await run(c.env.DB, `UPDATE channels SET ${sets.join(", ")} WHERE id = ?`, params);
  await logAudit(c.env, null, "channel.updated", "channel", c.req.param("id"), {});
  return c.json({ ok: true });
});

admin.get("/fees", async (c) => {
  return c.json({ fees: await query(c.env.DB, "SELECT * FROM fee_rules ORDER BY created_at DESC") });
});

admin.post("/fees", async (c) => {
  const body = await c.req.json().catch(() => null);
  if (!body?.service || !["zero", "fixed", "percent"].includes(body.kind)) throw validationError("service and a valid kind are required");
  const id = newId();
  await run(
    c.env.DB,
    "INSERT INTO fee_rules (id, service, kind, fixed_amount, percent, is_active, created_at) VALUES (?, ?, ?, ?, ?, 1, ?)",
    [id, body.service, body.kind, body.fixed_amount ?? null, body.percent ?? null, nowIso()],
  );
  await logAudit(c.env, null, "fee.created", "fee_rule", id, {});
  return c.json({ fee: { id } });
});

// ---- Users (owner administration) ----
admin.get("/users", async (c) => {
  const rows = await query(
    c.env.DB,
    "SELECT id, email, full_name, role, status, wallet_number, is_activated, created_at FROM users ORDER BY created_at DESC LIMIT 100",
  );
  return c.json({ users: rows });
});

admin.patch("/users/:id", async (c) => {
  const body = await c.req.json().catch(() => null);
  const sets: string[] = [];
  const params: unknown[] = [];
  if (["customer", "owner"].includes(body?.role)) { sets.push("role = ?"); params.push(body.role); }
  if (["pending_kyc", "verified", "rejected", "suspended"].includes(body?.status)) { sets.push("status = ?"); params.push(body.status); }
  if (typeof body?.is_activated === "boolean") { sets.push("is_activated = ?"); params.push(body.is_activated ? 1 : 0); }
  if (!sets.length) throw validationError("Nothing to update");
  params.push(c.req.param("id"));
  await run(c.env.DB, `UPDATE users SET ${sets.join(", ")}, updated_at = ? WHERE id = ?`, [...params.slice(0, -1), nowIso(), params[params.length - 1]]);
  await logAudit(c.env, null, "user.updated", "user", c.req.param("id"), {});
  return c.json({ ok: true });
});

/** Owner-only: verify an email without a link (fallback if email is unconfigured). */
admin.post("/users/:id/verify-email", async (c) => {
  await run(c.env.DB, "UPDATE users SET email_verified = 1, updated_at = ? WHERE id = ?", [nowIso(), c.req.param("id")]);
  await logAudit(c.env, null, "user.email_verified_by_owner", "user", c.req.param("id"), {});
  return c.json({ ok: true });
});

// ---- Reports / audit / support ----
admin.get("/reports/reconciliation", async (c) => {
  const wallets = await query<Record<string, unknown>>(c.env.DB, "SELECT available, reserved FROM wallets");
  const entries = await query<Record<string, unknown>>(c.env.DB, "SELECT debit, credit FROM ledger_entries");
  const walletTotal = wallets.reduce((s, w) => s + num(w.available) + num(w.reserved), 0);
  const debits = entries.reduce((s, e) => s + num(e.debit), 0);
  const credits = entries.reduce((s, e) => s + num(e.credit), 0);
  return c.json({
    wallets_count: wallets.length,
    wallet_total: walletTotal,
    ledger_entries: entries.length,
    ledger_debits: debits,
    ledger_credits: credits,
    ledger_balanced: debits === credits,
  });
});

admin.get("/audit", async (c) => {
  const rows = await query(
    c.env.DB,
    "SELECT id, actor_id, action, target_type, target_id, metadata, created_at FROM audit_log ORDER BY created_at DESC LIMIT 100",
  );
  return c.json({ audit: rows });
});

admin.get("/support/tickets", async (c) => {
  const rows = await query(
    c.env.DB,
    "SELECT id, user_id, title, category, status, created_at, updated_at FROM support_tickets ORDER BY updated_at DESC LIMIT 100",
  );
  return c.json({ tickets: rows });
});

admin.post("/support/tickets/:id/reply", async (c) => {
  const body = await c.req.json().catch(() => null);
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  if (!message) throw validationError("Message is required");
  if (/(password|pin|recovery code)/i.test(message)) {
    throw validationError("Support must never request passwords, PINs, or recovery codes");
  }
  await run(
    c.env.DB,
    "INSERT INTO ticket_messages (id, ticket_id, sender_id, body, is_owner_reply, created_at) VALUES (?, ?, NULL, ?, 1, ?)",
    [newId(), c.req.param("id"), message, nowIso()],
  );
  await run(c.env.DB, "UPDATE support_tickets SET status = 'answered', updated_at = ? WHERE id = ?", [nowIso(), c.req.param("id")]);
  await logAudit(c.env, null, "support.reply", "support_ticket", c.req.param("id"), {});
  return c.json({ ok: true });
});

export default admin;
export { bool };
