import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { first, query, run, num } from "../lib/d1";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { parseAmount } from "../lib/validate";
import { isFinancialEnabled, logAudit } from "../lib/index";
import { newId, nowIso } from "../lib/password";

const deposits = new Hono<{ Bindings: Env }>();

deposits.get("/channels", async (c) => {
  await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, code, name_ar, name_en, kind, is_enabled, instructions FROM channels WHERE kind = 'deposit' AND is_enabled = 1 ORDER BY sort_order",
  );
  return c.json({ channels: rows });
});

deposits.post("/", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Deposits are not enabled yet");
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const body = await c.req.json().catch(() => null);
  const channelId = typeof body?.channel_id === "string" ? body.channel_id : "";
  const amount = parseAmount(body?.amount);
  const reference = typeof body?.reference === "string" ? body.reference.trim() : "";
  if (!channelId || amount === null) throw validationError("channel_id and a positive amount are required");
  const channel = await first<{ id: string; is_enabled: number; min_amount: number | null; max_amount: number | null }>(
    c.env.DB, "SELECT id, is_enabled, min_amount, max_amount FROM channels WHERE id = ? AND kind = 'deposit'", [channelId],
  );
  if (!channel || !channel.is_enabled) throw new ApiError(422, "VALIDATION_ERROR", "Channel is not available");
  if ((channel.min_amount != null && amount < channel.min_amount) || (channel.max_amount != null && amount > channel.max_amount)) {
    throw validationError("Amount is outside the channel limits");
  }
  const id = newId();
  await run(
    c.env.DB,
    "INSERT INTO deposits (id, user_id, channel_id, amount, status, reference, created_at) VALUES (?, ?, ?, ?, 'awaiting_proof', ?, ?)",
    [id, userId, channelId, amount, reference || null, nowIso()],
  );
  await logAudit(c.env, userId, "deposit.created", "deposit", id, { amount });
  return c.json({ deposit_id: id, status: "awaiting_proof", amount });
});

deposits.post("/:id/proof", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Deposits are not enabled yet");
  const { userId } = await requireUser(c);
  const form = await c.req.formData();
  const file = form.get("file");
  if (typeof file === "string" || !file) throw validationError("file is required");
  const uploadFile = file as unknown as File;
  if (!c.env.FILES) throw featureDisabled("Proof uploads are not available on the free plan");
  if (uploadFile.size > 8 * 1024 * 1024) throw validationError("File must be at most 8 MB");
  const deposit = await first<{ id: string; user_id: string; status: string }>(
    c.env.DB, "SELECT id, user_id, status FROM deposits WHERE id = ?", [c.req.param("id")],
  );
  if (!deposit || deposit.user_id !== userId) throw new ApiError(404, "NOT_FOUND", "Deposit not found");
  if (deposit.status !== "awaiting_proof") throw new ApiError(409, "INVALID_STATE", "Proof can only be uploaded once");
  const key = `deposits/${userId}/${deposit.id}-${Date.now()}.jpg`;
  await c.env.FILES.put(key, await uploadFile.arrayBuffer(), { httpMetadata: { contentType: uploadFile.type || "image/jpeg" } });
  await run(c.env.DB, "UPDATE deposits SET status = 'pending_review', proof_path = ? WHERE id = ?", [key, deposit.id]);
  await logAudit(c.env, userId, "deposit.proof_uploaded", "deposit", deposit.id, {});
  return c.json({ deposit_id: deposit.id, status: "pending_review" });
});

deposits.get("/mine", async (c) => {
  const { userId } = await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, amount, status, reference, created_at, reviewed_at FROM deposits WHERE user_id = ? ORDER BY created_at DESC LIMIT 50",
    [userId],
  );
  return c.json({ deposits: rows });
});

export default deposits;
export { num };
