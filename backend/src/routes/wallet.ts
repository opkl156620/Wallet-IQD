import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { first, num } from "../lib/d1";
import { notFound } from "../lib/errors";

const wallet = new Hono<{ Bindings: Env }>();

wallet.get("/summary", async (c) => {
  const { userId } = await requireUser(c);
  const profile = await requireActivatedProfile(c.env, userId);
  const w = await first<Record<string, unknown>>(
    c.env.DB,
    "SELECT id, wallet_number, available, reserved, currency, updated_at FROM wallets WHERE user_id = ?",
    [userId],
  );
  if (!w) throw notFound("Wallet not found");
  return c.json({
    wallet: {
      wallet_number: String(w.wallet_number),
      available: num(w.available),
      reserved: num(w.reserved),
      total: num(w.available) + num(w.reserved),
      currency: String(w.currency ?? "IQD"),
      profile_status: profile.status,
    },
  });
});

wallet.get("/receive-info", async (c) => {
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const w = await first<{ wallet_number: string }>(c.env.DB, "SELECT wallet_number FROM wallets WHERE user_id = ?", [userId]);
  if (!w) throw notFound("Wallet not found");
  return c.json({
    wallet_number: w.wallet_number,
    qr_payload: `WASLAYN:WALLET:${w.wallet_number}`,
  });
});

export default wallet;
