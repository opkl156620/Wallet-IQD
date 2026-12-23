import { Hono } from "hono";
import type { Env } from "../env";
import { first, run, query, num } from "../lib/d1";
import { requireUser, loadProfile } from "../lib/auth";
import { featureDisabled, invalidState, notFound, validationError } from "../lib/errors";
import { isKycEnabled, logAudit } from "../lib/index";
import { newId, nowIso } from "../lib/password";

const profile = new Hono<{ Bindings: Env }>();

profile.get("/me", async (c) => {
  const { userId } = await requireUser(c);
  const data = await loadProfile(c.env, userId);
  if (!data) throw notFound("Profile not found");
  let wallet = null;
  if (data.wallet_number) {
    const w = await first<Record<string, unknown>>(
      c.env.DB,
      "SELECT id, wallet_number, available, reserved, currency FROM wallets WHERE user_id = ?",
      [userId],
    );
    if (w) {
      wallet = {
        id: String(w.id),
        wallet_number: String(w.wallet_number),
        available: num(w.available),
        reserved: num(w.reserved),
        currency: String(w.currency ?? "IQD"),
      };
    }
  }
  return c.json({ profile: data, wallet });
});

profile.patch("/me", async (c) => {
  const { userId } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const fullName = typeof body?.full_name === "string" ? body.full_name.trim() : "";
  if (!fullName) throw validationError("Full name is required");
  await run(c.env.DB, "UPDATE users SET full_name = ?, updated_at = ? WHERE id = ?", [fullName, nowIso(), userId]);
  return c.json({ ok: true });
});

profile.get("/kyc/status", async (c) => {
  const { userId } = await requireUser(c);
  const data = await first<Record<string, unknown>>(
    c.env.DB,
    "SELECT id, status, submitted_at, reviewed_at, rejection_reason, created_at FROM kyc_requests WHERE user_id = ? ORDER BY created_at DESC LIMIT 1",
    [userId],
  );
  return c.json({ kyc: data ?? null });
});

/** Upload one KYC document to the private R2 bucket; only the key is stored. */
profile.post("/kyc/upload", async (c) => {
  if (!isKycEnabled(c.env)) throw featureDisabled("KYC is disabled");
  const { userId } = await requireUser(c);
  const form = await c.req.formData();
  const kind = String(form.get("kind") ?? "");
  const file = form.get("file");
  if (!["id_front", "id_back", "selfie"].includes(kind)) throw validationError("Invalid document kind");
  if (typeof file === "string" || !file) throw validationError("file is required");
  const uploadFile = file as unknown as File;
  if (uploadFile.size > 8 * 1024 * 1024) throw validationError("File must be at most 8 MB");
  if (!uploadFile.type.toLowerCase().startsWith("image/")) throw validationError("Only images are accepted");
  if (!c.env.FILES) throw featureDisabled("Document uploads are not available on the free plan");
  const ext = uploadFile.type.includes("png") ? "png" : "jpg";
  const key = `kyc/${userId}/${kind}-${Date.now()}.${ext}`;
  await c.env.FILES.put(key, await uploadFile.arrayBuffer(), {
    httpMetadata: { contentType: uploadFile.type },
  });
  const docId = newId();
  await run(
    c.env.DB,
    "INSERT INTO kyc_documents (id, user_id, kind, storage_path, mime_type, created_at) VALUES (?, ?, ?, ?, ?, ?)",
    [docId, userId, kind, key, uploadFile.type, nowIso()],
  );
  await logAudit(c.env, userId, "kyc.document_upload", "kyc_document", docId, { kind });
  return c.json({ document_id: docId, kind });
});

profile.post("/kyc/submit", async (c) => {
  if (!isKycEnabled(c.env)) throw featureDisabled("KYC is disabled");
  const { userId } = await requireUser(c);
  const docs = await query(c.env.DB, "SELECT id FROM kyc_documents WHERE user_id = ?", [userId]);
  if (docs.length < 3) throw invalidState("Upload ID front, ID back, and selfie first");
  const existing = await first<{ id: string; status: string }>(
    c.env.DB,
    "SELECT id, status FROM kyc_requests WHERE user_id = ? AND status IN ('pending', 'under_review') LIMIT 1",
    [userId],
  );
  if (existing) return c.json({ kyc_request_id: existing.id, status: existing.status, duplicate: true });
  const id = newId();
  await run(
    c.env.DB,
    "INSERT INTO kyc_requests (id, user_id, status, submitted_at, created_at) VALUES (?, ?, 'pending', ?, ?)",
    [id, userId, nowIso(), nowIso()],
  );
  await run(c.env.DB, "UPDATE users SET status = 'pending_kyc', updated_at = ? WHERE id = ?", [nowIso(), userId]);
  await logAudit(c.env, userId, "kyc.submitted", "kyc_request", id, {});
  return c.json({ kyc_request_id: id, status: "pending" });
});

export default profile;
