import { Hono } from "hono";
import type { Env } from "../env";
import { requireUser } from "../lib/auth";
import { first, query, run } from "../lib/d1";
import { validationError } from "../lib/errors";
import { logAudit } from "../lib/index";
import { newId, nowIso } from "../lib/password";

const misc = new Hono<{ Bindings: Env }>();

misc.get("/history", async (c) => {
  const { userId } = await requireUser(c);
  const limit = Math.min(Math.max(Number(c.req.query("limit") ?? 30) || 30, 1), 100);
  const rows = await query(
    c.env.DB,
    "SELECT id, kind, status, amount, fee, reference, created_at, completed_at FROM operations WHERE actor_id = ? ORDER BY created_at DESC LIMIT ?",
    [userId, limit],
  );
  return c.json({ operations: rows });
});

misc.get("/notifications", async (c) => {
  const { userId } = await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, title_ar, title_en, body_ar, body_en, type, is_read, created_at FROM notifications WHERE user_id = ? ORDER BY created_at DESC LIMIT 50",
    [userId],
  );
  return c.json({ notifications: rows });
});

misc.post("/notifications/:id/read", async (c) => {
  const { userId } = await requireUser(c);
  await run(c.env.DB, "UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?", [c.req.param("id"), userId]);
  return c.json({ ok: true });
});

misc.post("/support/tickets", async (c) => {
  const { userId } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const title = typeof body?.title === "string" ? body.title.trim() : "";
  const category = typeof body?.category === "string" ? body.category : "other";
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  if (!title || !message) throw validationError("Title and message are required");
  if (/(password|pin|recovery)/i.test(message)) {
    throw validationError("Support never asks for passwords, PINs, or recovery codes");
  }
  const id = newId();
  await run(
    c.env.DB,
    "INSERT INTO support_tickets (id, user_id, title, category, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'open', ?, ?)",
    [id, userId, title, category, nowIso(), nowIso()],
  );
  await run(c.env.DB, "INSERT INTO ticket_messages (id, ticket_id, sender_id, body, created_at) VALUES (?, ?, ?, ?, ?)", [newId(), id, userId, message, nowIso()]);
  await logAudit(c.env, userId, "support.ticket_created", "support_ticket", id, {});
  return c.json({ ticket_id: id, status: "open" });
});

misc.get("/support/tickets", async (c) => {
  const { userId } = await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, title, category, status, created_at, updated_at FROM support_tickets WHERE user_id = ? ORDER BY updated_at DESC LIMIT 30",
    [userId],
  );
  return c.json({ tickets: rows });
});

misc.get("/support/tickets/:id/messages", async (c) => {
  const { userId } = await requireUser(c);
  const ticket = await first<{ id: string }>(c.env.DB, "SELECT id FROM support_tickets WHERE id = ? AND user_id = ?", [c.req.param("id"), userId]);
  if (!ticket) return c.json({ messages: [] });
  const rows = await query(
    c.env.DB,
    "SELECT id, sender_id, body, created_at FROM ticket_messages WHERE ticket_id = ? ORDER BY created_at",
    [ticket.id],
  );
  return c.json({ messages: rows });
});

misc.post("/support/tickets/:id/messages", async (c) => {
  const { userId } = await requireUser(c);
  const body = await c.req.json().catch(() => null);
  const message = typeof body?.message === "string" ? body.message.trim() : "";
  if (!message) throw validationError("Message is required");
  const ticket = await first<{ id: string }>(c.env.DB, "SELECT id FROM support_tickets WHERE id = ? AND user_id = ?", [c.req.param("id"), userId]);
  if (!ticket) return c.json({ ok: false });
  await run(c.env.DB, "INSERT INTO ticket_messages (id, ticket_id, sender_id, body, created_at) VALUES (?, ?, ?, ?, ?)", [newId(), ticket.id, userId, message, nowIso()]);
  await run(c.env.DB, "UPDATE support_tickets SET status = 'open', updated_at = ? WHERE id = ?", [nowIso(), ticket.id]);
  return c.json({ ok: true });
});

export default misc;
