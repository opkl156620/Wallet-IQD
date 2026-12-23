import { Hono } from "hono";
import type { Env } from "../env";
import { requireUser, loadProfile } from "../lib/auth";
import { createAdminClient, createUserClient } from "../lib/supabase";
import { featureDisabled, invalidState, notFound, validationError } from "../lib/errors";
import { isKycEnabled, logAudit } from "../lib/index";

const profile = new Hono<{ Bindings: Env }>();

profile.get("/me", async (c) => {
  const { user, accessToken } = await requireUser(c);
  const data = await loadProfile(c.env, user.id);
  if (!data) throw notFound("Profile not found");
  // Wallet summary only when a wallet exists — never fabricate balances.
  let wallet = null;
  if (data.wallet_number) {
    const client = createUserClient(c.env, accessToken);
    const { data: w } = await client
      .from("wallets")
      .select("id, wallet_number, available, reserved, currency")
      .eq("user_id", user.id)
      .maybeSingle();
    wallet = w ?? null;
  }
  return c.json({ profile: data, wallet });
});

profile.patch("/me", async (c) => {
  const { user } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const fullName = typeof body?.full_name === "string" ? body.full_name.trim() : "";
  if (!fullName) throw validationError("Full name is required");
  const admin = createAdminClient(c.env);
  const { error } = await admin.from("profiles").update({ full_name: fullName }).eq("id", user.id);
  if (error) throw new Error(error.message);
  return c.json({ ok: true });
});

// ---- KYC ----

profile.get("/kyc/status", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("kyc_requests")
    .select("id, status, submitted_at, reviewed_at, rejection_reason, created_at")
    .eq("user_id", user.id)
    .order("created_at", { ascending: false })
    .limit(1)
    .maybeSingle();
  return c.json({ kyc: data ?? null });
});

/**
 * Upload one KYC document. The image goes to a private Storage bucket via
 * the service_role client; only its storage path is recorded. The client
 * never receives a public URL.
 */
profile.post("/kyc/upload", async (c) => {
  if (!isKycEnabled(c.env)) throw featureDisabled("KYC is disabled");
  const { user } = await requireUser(c);
  const form = await c.req.formData();
  const kind = String(form.get("kind") ?? "");
  const file = form.get("file");
  if (!["id_front", "id_back", "selfie"].includes(kind)) throw validationError("Invalid document kind");
  const uploadFile = file as unknown as File | undefined;
  if (!uploadFile) throw validationError("file is required");
  if (uploadFile.size > 8 * 1024 * 1024) throw validationError("File must be at most 8 MB");
  const type = uploadFile.type.toLowerCase();
  if (!type.startsWith("image/")) throw validationError("Only images are accepted");

  const admin = createAdminClient(c.env);
  const ext = type.includes("png") ? "png" : "jpg";
  const path = `${user.id}/${kind}-${Date.now()}.${ext}`;
  const { error: uploadError } = await admin.storage
    .from("kyc-documents")
    .upload(path, uploadFile, { contentType: type, upsert: false });
  if (uploadError) throw new Error(`storage upload failed: ${uploadError.message}`);

  const { data, error } = await admin.from("kyc_documents").insert({
    user_id: user.id,
    kind,
    storage_path: path,
    mime_type: type,
  }).select("id").single();
  if (error) {
    await admin.storage.from("kyc-documents").remove([path]).catch(() => undefined);
    throw new Error(error.message);
  }
  await logAudit(c.env, user.id, "kyc.document_upload", "kyc_document", data.id, { kind });
  return c.json({ document_id: data.id, kind });
});

profile.post("/kyc/submit", async (c) => {
  if (!isKycEnabled(c.env)) throw featureDisabled("KYC is disabled");
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { count } = await admin
    .from("kyc_documents")
    .select("id", { count: "exact", head: true })
    .eq("user_id", user.id);
  if (!count || count < 3) throw invalidState("Upload ID front, ID back, and selfie first");
  const { data: existing } = await admin
    .from("kyc_requests")
    .select("id, status")
    .eq("user_id", user.id)
    .in("status", ["pending", "under_review"])
    .maybeSingle();
  if (existing) return c.json({ kyc_request_id: existing.id, status: existing.status, duplicate: true });
  const { data, error } = await admin
    .from("kyc_requests")
    .insert({ user_id: user.id, status: "pending", submitted_at: new Date().toISOString() })
    .select("id")
    .single();
  if (error) throw new Error(error.message);
  await admin.from("profiles").update({ status: "pending_kyc" }).eq("id", user.id);
  await logAudit(c.env, user.id, "kyc.submitted", "kyc_request", data.id, {});
  return c.json({ kyc_request_id: data.id, status: "pending" });
});

export default profile;
