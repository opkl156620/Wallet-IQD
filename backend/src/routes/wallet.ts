import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { createUserClient } from "../lib/supabase";
import { notFound } from "../lib/errors";

const wallet = new Hono<{ Bindings: Env }>();

wallet.get("/summary", async (c) => {
  const { user, accessToken } = await requireUser(c);
  const profile = await requireActivatedProfile(c.env, user.id);
  const client = createUserClient(c.env, accessToken);
  const { data, error } = await client
    .from("wallets")
    .select("id, wallet_number, available, reserved, currency, updated_at")
    .eq("user_id", user.id)
    .maybeSingle();
  if (error || !data) throw notFound("Wallet not found");
  return c.json({
    wallet: {
      wallet_number: data.wallet_number,
      available: data.available,
      reserved: data.reserved,
      total: data.available + data.reserved,
      currency: data.currency,
      profile_status: profile.status,
    },
  });
});

wallet.get("/receive-info", async (c) => {
  const { user, accessToken } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const client = createUserClient(c.env, accessToken);
  const { data } = await client
    .from("wallets")
    .select("wallet_number")
    .eq("user_id", user.id)
    .maybeSingle();
  if (!data) throw notFound("Wallet not found");
  // QR payload carries only the wallet number — never secrets.
  return c.json({
    wallet_number: data.wallet_number,
    qr_payload: `WASLAYN:WALLET:${data.wallet_number}`,
  });
});

export default wallet;
