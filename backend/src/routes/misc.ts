import { Hono } from "hono";
import type { Env } from "../env";
import { requireUser } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { validationError } from "../lib/errors";
import { logAudit } from "../lib/index";

const misc = new Hono<{ Bindings: Env }>();

// ---- History: operations + ledger movements, from the server only. ----
misc.get("/history", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const limit = Math.min(Math.max(Number(c.req.query("limit") ?? 30) || 30, 1), 100);
  const { data } = await admin
    .from("operations")
    .select("id, kind, status, amount, fee, reference, created_at, completed_at")
    .eq("actor_id", user.id)
    .order("created_at", { ascending: false })
    .limit(limit);
  return c.json({ operations: data ?? [] });
});

// ---- Notifications: internal inbox synced on demand (no Firebase). ----
misc.get("/notifications", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("notifications")
    .select("id, title_ar, title_en, body_ar, body_en, type, is_read, created_at")
    .eq("user_id", user.id)
    .order("created_at", { ascending: false })
    .limit(50);
  return c.json({ notifications: data ?? [] });
});

misc.post("/notifications/:id/read", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { error } = await admin
    .from("notifications")
    .update({ is_read: true })
    .eq("id", c.req.param("id"))
    .eq("user_id", user.id);
  if (error) throw new Error(error.message);
  return c.json({ ok: true });
});

// ---- Support tickets (local, server-backed; never asks for passwords). ----
misc.post("/support/tickets", async (c) => {
  const { user } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const title = typeof body?.title === "string" ? body.title.trim() : "";
  const category = typeof body?.category === "string" ? body.category : "other";
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  if (!title || !message) throw validationError("Title and message are required");
  if (/(password|pin|recovery)/i.test(message)) {
    throw validationError("Support never asks for passwords, PINs, or recovery codes");
  }
  const admin = createAdminClient(c.env);
  const { data, error } = await admin.from("support_tickets").insert({
    user_id: user.id,
    title,
    category,
    status: "open",
  }).select("id").single();
  if (error) throw new Error(error.message);
  await admin.from("ticket_messages").insert({ ticket_id: data.id, sender_id: user.id, body: message });
  await logAudit(c.env, user.id, "support.ticket_created", "support_ticket", data.id, {});
  return c.json({ ticket_id: data.id, status: "open" });
});

misc.get("/support/tickets", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("support_tickets")
    .select("id, title, category, status, created_at, updated_at")
    .eq("user_id", user.id)
    .order("updated_at", { ascending: false })
    .limit(30);
  return c.json({ tickets: data ?? [] });
});

misc.get("/support/tickets/:id/messages", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data: ticket } = await admin
    .from("support_tickets")
    .select("id")
    .eq("id", c.req.param("id"))
    .eq("user_id", user.id)
    .maybeSingle();
  if (!ticket) return c.json({ messages: [] });
  const { data } = await admin
    .from("ticket_messages")
    .select("id, sender_id, body, created_at")
    .eq("ticket_id", ticket.id)
    .order("created_at");
  return c.json({ messages: data ?? [] });
});

misc.post("/support/tickets/:id/messages", async (c) => {
  const { user } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  if (!message) throw validationError("Message is required");
  const admin = createAdminClient(c.env);
  const { data: ticket } = await admin
    .from("support_tickets")
    .select("id")
    .eq("id", c.req.param("id"))
    .eq("user_id", user.id)
    .maybeSingle();
  if (!ticket) return c.json({ ok: false });
  await admin.from("ticket_messages").insert({ ticket_id: ticket.id, sender_id: user.id, body: message });
  await admin.from("support_tickets").update({ status: "open", updated_at: new Date().toISOString() }).eq("id", ticket.id);
  return c.json({ ok: true });
});

export default misc;
