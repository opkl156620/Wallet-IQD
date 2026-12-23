import { Hono, type Context } from "hono";
import type { Env } from "../env";
import { requireOwner } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { isFinancialEnabled, logAudit } from "../lib/index";

const admin = new Hono<{ Bindings: Env }>();

admin.use("*", async (c, next) => {
  await requireOwner(c);
  await next();
});

admin.get("/dashboard", async (c) => {
  const adminClient = createAdminClient(c.env);
  const [wallets, pendingKyc, pendingDeposits, pendingWithdrawals, ops] = await Promise.all([
    adminClient.from("wallets").select("available, reserved"),
    adminClient.from("kyc_requests").select("id", { count: "exact", head: true }).eq("status", "pending"),
    adminClient.from("deposits").select("id", { count: "exact", head: true }).eq("status", "pending_review"),
    adminClient.from("withdrawals").select("id", { count: "exact", head: true }).in("status", ["held", "pending_payout"]),
    adminClient.from("operations").select("amount", { count: "exact", head: true }).eq("status", "completed"),
  ]);
  const walletRows = wallets.data ?? [];
  const totalAvailable = walletRows.reduce((s, w) => s + Number(w.available ?? 0), 0);
  const totalReserved = walletRows.reduce((s, w) => s + Number(w.reserved ?? 0), 0);
  const { data: ledgerSum } = await adminClient
    .from("ledger_entries")
    .select("debit, credit");
  const debitSum = (ledgerSum ?? []).reduce((s, e) => s + Number(e.debit ?? 0), 0);
  const creditSum = (ledgerSum ?? []).reduce((s, e) => s + Number(e.credit ?? 0), 0);
  return c.json({
    financial_enabled: isFinancialEnabled(c.env),
    wallets: { count: walletRows.length, total_available: totalAvailable, total_reserved: totalReserved },
    queues: {
      pending_kyc: pendingKyc.count ?? 0,
      pending_deposits: pendingDeposits.count ?? 0,
      pending_withdrawals: pendingWithdrawals.count ?? 0,
    },
    completed_operations: ops.count ?? 0,
    ledger_balanced: debitSum === creditSum,
    ledger_debits: debitSum,
    ledger_credits: creditSum,
  });
});

// ---- KYC review ----
admin.get("/kyc/queue", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient
    .from("kyc_requests")
    .select("id, user_id, status, submitted_at, created_at, profiles!inner(email, full_name)")
    .in("status", ["pending", "under_review"])
    .order("created_at");
  return c.json({ requests: data ?? [] });
});

admin.get("/kyc/:id", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data: request } = await adminClient
    .from("kyc_requests")
    .select("*")
    .eq("id", c.req.param("id"))
    .maybeSingle();
  if (!request) throw new ApiError(404, "NOT_FOUND", "KYC request not found");
  const { data: docs } = await adminClient
    .from("kyc_documents")
    .select("id, kind, mime_type, created_at")
    .eq("user_id", request.user_id);
  return c.json({ request, documents: docs ?? [] });
});

/** Short-lived signed URLs for private KYC images (owner review only). */
admin.get("/kyc/:id/documents/:docId/signed-url", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data: doc } = await adminClient
    .from("kyc_documents")
    .select("storage_path")
    .eq("id", c.req.param("docId"))
    .maybeSingle();
  if (!doc) throw new ApiError(404, "NOT_FOUND", "Document not found");
  const { data, error } = await adminClient.storage
    .from("kyc-documents")
    .createSignedUrl(doc.storage_path, 300);
  if (error || !data) throw new Error(error?.message ?? "signed URL failed");
  return c.json({ url: data.signedUrl, expires_in: 300 });
});

async function reviewKyc(c: Context<{ Bindings: Env }>,
  decision: "approve" | "reject" | "request_correction",
) {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  const requestId = c.req.param("id") ?? "";
  const reason: string = typeof body?.reason === "string" ? body.reason.trim() : "";
  if (decision !== "approve" && !reason) throw validationError("A reason is required");
  const adminClient = createAdminClient(c.env);
  const { data: request } = await adminClient
    .from("kyc_requests")
    .select("id, user_id, status")
    .eq("id", requestId)
    .maybeSingle();
  if (!request || request.status !== "pending") throw new ApiError(409, "INVALID_STATE", "Request is not pending");
  const newStatus = decision === "approve" ? "approved" : decision === "reject" ? "rejected" : "correction_requested";
  await adminClient.from("kyc_requests").update({
    status: newStatus,
    reviewed_at: new Date().toISOString(),
    reviewed_by: user.id,
    rejection_reason: reason || null,
  }).eq("id", requestId);
  await logAudit(c.env, user.id, `kyc.${decision}`, "kyc_request", requestId, { reason });
  if (decision === "approve") {
    // Issue exactly one wallet, zeroed, via RPC (idempotent).
    const { error } = await adminClient.rpc("issue_wallet", { p_user_id: request.user_id });
    if (error) throw new Error(error.message);
    await adminClient.from("profiles").update({ status: "verified" }).eq("id", request.user_id);
  } else if (decision === "reject") {
    await adminClient.from("profiles").update({ status: "rejected" }).eq("id", request.user_id);
  }
  return c.json({ ok: true, status: newStatus });
}

admin.post("/kyc/:id/approve", (c) => reviewKyc(c, "approve"));
admin.post("/kyc/:id/reject", (c) => reviewKyc(c, "reject"));
admin.post("/kyc/:id/request-correction", (c) => reviewKyc(c, "request_correction"));

// ---- Deposits ----
admin.get("/deposits/queue", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient
    .from("deposits")
    .select("id, user_id, amount, status, reference, proof_path, created_at, profiles!inner(email, full_name)")
    .eq("status", "pending_review")
    .order("created_at");
  return c.json({ deposits: data ?? [] });
});

async function reviewDeposit(c: Context<{ Bindings: Env }>, decision: "approve" | "reject") {
  const { user } = await requireOwner(c);
  if (decision === "approve" && !isFinancialEnabled(c.env)) throw featureDisabled("Deposits are not enabled yet");
  const body = await c.req.json().catch(() => null);
  const reason: string = typeof body?.reason === "string" ? body.reason.trim() : "";
  const adminClient = createAdminClient(c.env);
  const { data: deposit } = await adminClient
    .from("deposits")
    .select("id, user_id, amount, status")
    .eq("id", c.req.param("id"))
    .maybeSingle();
  if (!deposit || deposit.status !== "pending_review") throw new ApiError(409, "INVALID_STATE", "Deposit is not pending review");
  if (decision === "approve") {
    const { error } = await adminClient.rpc("approve_deposit", {
      p_deposit_id: deposit.id,
      p_owner_id: user.id,
    });
    if (error) throw new Error(error.message);
    await adminClient.from("deposits").update({ status: "approved", reviewed_at: new Date().toISOString(), reviewed_by: user.id }).eq("id", deposit.id);
  } else {
    await adminClient.from("deposits").update({ status: "rejected", reviewed_at: new Date().toISOString(), reviewed_by: user.id, rejection_reason: reason || null }).eq("id", deposit.id);
  }
  await logAudit(c.env, user.id, `deposit.${decision}`, "deposit", deposit.id, { reason });
  return c.json({ ok: true, status: decision === "approve" ? "approved" : "rejected" });
}

admin.post("/deposits/:id/approve", (c) => reviewDeposit(c, "approve"));
admin.post("/deposits/:id/reject", (c) => reviewDeposit(c, "reject"));

// ---- Withdrawals ----
admin.get("/withdrawals/queue", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient
    .from("withdrawals")
    .select("id, user_id, amount, fee, destination, status, created_at, profiles!inner(email, full_name)")
    .in("status", ["held", "pending_payout"])
    .order("created_at");
  return c.json({ withdrawals: data ?? [] });
});

admin.post("/withdrawals/:id/start-payout", async (c) => {
  const { user } = await requireOwner(c);
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Withdrawals are not enabled yet");
  const adminClient = createAdminClient(c.env);
  const { error } = await adminClient.rpc("start_withdrawal_payout", { p_withdrawal_id: c.req.param("id") });
  if (error) throw new ApiError(409, "INVALID_STATE", error.message);
  await logAudit(c.env, user.id, "withdrawal.payout_started", "withdrawal", c.req.param("id"), {});
  return c.json({ ok: true, status: "payout_in_progress" });
});

admin.post("/withdrawals/:id/settle", async (c) => {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  const outcome = body?.outcome;
  if (outcome !== "success" && outcome !== "failed") throw validationError("outcome must be success or failed");
  const adminClient = createAdminClient(c.env);
  const { error } = await adminClient.rpc("settle_withdrawal", {
    p_withdrawal_id: c.req.param("id"),
    p_outcome: outcome,
    p_owner_id: user.id,
  });
  if (error) throw new ApiError(409, "INVALID_STATE", error.message);
  await logAudit(c.env, user.id, `withdrawal.settle_${outcome}`, "withdrawal", c.req.param("id"), {});
  return c.json({ ok: true, status: outcome === "success" ? "settled" : "failed_released" });
});

// ---- Products / channels / fees ----
admin.get("/products", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient.from("products").select("*").order("sort_order");
  return c.json({ products: data ?? [] });
});

admin.post("/products", async (c) => {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  if (!body?.title_ar || !body?.title_en || typeof body?.price !== "number" || body.price <= 0) {
    throw validationError("title_ar, title_en and a positive price are required");
  }
  const adminClient = createAdminClient(c.env);
  const { data, error } = await adminClient.from("products").insert({
    title_ar: body.title_ar,
    title_en: body.title_en,
    type: body.type === "manual_service" ? "manual_service" : "code",
    price: body.price,
    currency: "IQD",
    category: body.category ?? null,
    description_ar: body.description_ar ?? null,
    description_en: body.description_en ?? null,
    max_per_order: body.max_per_order ?? null,
    is_active: body.is_active !== false,
  }).select("*").single();
  if (error) throw new Error(error.message);
  await logAudit(c.env, user.id, "product.created", "product", data.id, {});
  return c.json({ product: data });
});

admin.patch("/products/:id", async (c) => {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  const patch: Record<string, unknown> = {};
  if (typeof body?.title_ar === "string") patch.title_ar = body.title_ar;
  if (typeof body?.title_en === "string") patch.title_en = body.title_en;
  if (typeof body?.price === "number" && body.price > 0) patch.price = body.price;
  if (typeof body?.is_active === "boolean") patch.is_active = body.is_active;
  if (typeof body?.max_per_order === "number") patch.max_per_order = body.max_per_order;
  if (Object.keys(patch).length === 0) throw validationError("Nothing to update");
  const adminClient = createAdminClient(c.env);
  const { data, error } = await adminClient.from("products").update(patch).eq("id", c.req.param("id")).select("*").single();
  if (error) throw new Error(error.message);
  await logAudit(c.env, user.id, "product.updated", "product", data.id, { patch });
  return c.json({ product: data });
});

admin.get("/channels", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient.from("channels").select("*").order("sort_order");
  return c.json({ channels: data ?? [] });
});

admin.patch("/channels/:id", async (c) => {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  const patch: Record<string, unknown> = {};
  if (typeof body?.is_enabled === "boolean") patch.is_enabled = body.is_enabled;
  if (typeof body?.min_amount === "number") patch.min_amount = body.min_amount;
  if (typeof body?.max_amount === "number") patch.max_amount = body.max_amount;
  if (typeof body?.instructions === "string") patch.instructions = body.instructions;
  if (Object.keys(patch).length === 0) throw validationError("Nothing to update");
  const adminClient = createAdminClient(c.env);
  const { data, error } = await adminClient.from("channels").update(patch).eq("id", c.req.param("id")).select("*").single();
  if (error) throw new Error(error.message);
  await logAudit(c.env, user.id, "channel.updated", "channel", data.id, { patch });
  return c.json({ channel: data });
});

admin.get("/fees", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient.from("fee_rules").select("*").order("created_at", { ascending: false });
  return c.json({ fees: data ?? [] });
});

admin.post("/fees", async (c) => {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  const kind = body?.kind;
  if (!body?.service || !["zero", "fixed", "percent"].includes(kind)) throw validationError("service and a valid kind are required");
  const adminClient = createAdminClient(c.env);
  const { data, error } = await adminClient.from("fee_rules").insert({
    service: body.service,
    kind,
    fixed_amount: body.fixed_amount ?? null,
    percent: body.percent ?? null,
    is_active: true,
  }).select("*").single();
  if (error) throw new Error(error.message);
  await logAudit(c.env, user.id, "fee.created", "fee_rule", data.id, {});
  return c.json({ fee: data });
});

// ---- Reports / audit / support ----
admin.get("/reports/reconciliation", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data: wallets } = await adminClient.from("wallets").select("available, reserved");
  const { data: entries } = await adminClient.from("ledger_entries").select("debit, credit, kind");
  const rows = entries ?? [];
  const debits = rows.reduce((s, e) => s + Number(e.debit ?? 0), 0);
  const credits = rows.reduce((s, e) => s + Number(e.credit ?? 0), 0);
  const walletTotal = (wallets ?? []).reduce((s, w) => s + Number(w.available ?? 0) + Number(w.reserved ?? 0), 0);
  return c.json({
    wallets_count: wallets?.length ?? 0,
    wallet_total: walletTotal,
    ledger_entries: rows.length,
    ledger_debits: debits,
    ledger_credits: credits,
    ledger_balanced: debits === credits,
  });
});

admin.get("/audit", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient
    .from("audit_log")
    .select("id, actor_id, action, target_type, target_id, metadata, created_at")
    .order("created_at", { ascending: false })
    .limit(100);
  return c.json({ audit: data ?? [] });
});

admin.get("/support/tickets", async (c) => {
  const adminClient = createAdminClient(c.env);
  const { data } = await adminClient
    .from("support_tickets")
    .select("id, user_id, title, category, status, created_at, updated_at")
    .order("updated_at", { ascending: false })
    .limit(100);
  return c.json({ tickets: data ?? [] });
});

admin.post("/support/tickets/:id/reply", async (c) => {
  const { user } = await requireOwner(c);
  const body = await c.req.json().catch(() => null);
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  if (!message) throw validationError("Message is required");
  if (/(password|pin|recovery code)/i.test(message)) {
    throw validationError("Support must never request passwords, PINs, or recovery codes");
  }
  const adminClient = createAdminClient(c.env);
  await adminClient.from("ticket_messages").insert({ ticket_id: c.req.param("id"), sender_id: user.id, body: message, is_owner_reply: true });
  await adminClient.from("support_tickets").update({ status: "answered", updated_at: new Date().toISOString() }).eq("id", c.req.param("id"));
  await logAudit(c.env, user.id, "support.reply", "support_ticket", c.req.param("id"), {});
  return c.json({ ok: true });
});

export default admin;
