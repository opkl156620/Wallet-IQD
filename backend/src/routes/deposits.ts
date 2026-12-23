import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { parseAmount } from "../lib/validate";
import { isFinancialEnabled, logAudit } from "../lib/index";

const deposits = new Hono<{ Bindings: Env }>();

deposits.get("/channels", async (c) => {
  await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("channels")
    .select("id, code, name_ar, name_en, kind, is_enabled, instructions")
    .eq("kind", "deposit")
    .eq("is_enabled", true)
    .order("sort_order");
  return c.json({ channels: data ?? [] });
});

deposits.post("/", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Deposits are not enabled yet");
  const { user } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const body = await c.req.json().catch(() => null);
  const channelId = typeof body?.channel_id === "string" ? body.channel_id : "";
  const amount = parseAmount(body?.amount);
  const reference = typeof body?.reference === "string" ? body.reference.trim() : "";
  if (!channelId || amount === null) throw validationError("channel_id and a positive amount are required");
  const admin = createAdminClient(c.env);
  const { data: channel } = await admin
    .from("channels")
    .select("id, is_enabled, min_amount, max_amount")
    .eq("id", channelId)
    .eq("kind", "deposit")
    .maybeSingle();
  if (!channel || !channel.is_enabled) throw new ApiError(422, "VALIDATION_ERROR", "Channel is not available");
  if ((channel.min_amount && amount < channel.min_amount) || (channel.max_amount && amount > channel.max_amount)) {
    throw validationError("Amount is outside the channel limits");
  }
  const { data, error } = await admin.from("deposits").insert({
    user_id: user.id,
    channel_id: channelId,
    amount,
    reference: reference || null,
    status: "awaiting_proof",
  }).select("id, status, amount").single();
  if (error) throw new Error(error.message);
  await logAudit(c.env, user.id, "deposit.created", "deposit", data.id, { amount });
  return c.json({ deposit_id: data.id, status: data.status, amount: data.amount });
});

deposits.post("/:id/proof", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Deposits are not enabled yet");
  const { user } = await requireUser(c);
  const form = await c.req.formData();
  const file = form.get("file");
  const uploadFile = file as unknown as File | undefined;
  if (!uploadFile) throw validationError("file is required");
  if (uploadFile.size > 8 * 1024 * 1024) throw validationError("File must be at most 8 MB");
  const admin = createAdminClient(c.env);
  const { data: deposit } = await admin
    .from("deposits")
    .select("id, user_id, status")
    .eq("id", c.req.param("id"))
    .maybeSingle();
  if (!deposit || deposit.user_id !== user.id) throw new ApiError(404, "NOT_FOUND", "Deposit not found");
  if (deposit.status !== "awaiting_proof") throw new ApiError(409, "INVALID_STATE", "Proof can only be uploaded once");
  const path = `${user.id}/${deposit.id}-${Date.now()}.jpg`;
  const { error } = await admin.storage.from("deposit-proofs").upload(path, uploadFile, { contentType: uploadFile.type || "image/jpeg" });
  if (error) throw new Error(error.message);
  await admin.from("deposits").update({ status: "pending_review", proof_path: path }).eq("id", deposit.id);
  await logAudit(c.env, user.id, "deposit.proof_uploaded", "deposit", deposit.id, {});
  return c.json({ deposit_id: deposit.id, status: "pending_review" });
});

deposits.get("/mine", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("deposits")
    .select("id, amount, status, reference, created_at, reviewed_at")
    .eq("user_id", user.id)
    .order("created_at", { ascending: false })
    .limit(50);
  return c.json({ deposits: data ?? [] });
});

export default deposits;
