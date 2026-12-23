import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { createAdminClient } from "../lib/supabase";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { isFinancialEnabled, logAudit } from "../lib/index";

const store = new Hono<{ Bindings: Env }>();

store.get("/catalog", async (c) => {
  await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("products")
    .select("id, title_ar, title_en, type, price, currency, category, image_path, is_active, sort_order")
    .eq("is_active", true)
    .order("sort_order");
  return c.json({ products: data ?? [] });
});

store.get("/products/:id", async (c) => {
  await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("products")
    .select("*")
    .eq("id", c.req.param("id"))
    .eq("is_active", true)
    .maybeSingle();
  if (!data) throw new ApiError(404, "NOT_FOUND", "Product not found");
  return c.json({ product: data });
});

/** Creates a price offer valid for 5 minutes (server-side expiry). */
store.post("/offers", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Store purchases are not enabled yet");
  const { user } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const body = await c.req.json().catch(() => null);
  const productId = typeof body?.product_id === "string" ? body.product_id : "";
  const quantity = typeof body?.quantity === "number" ? Math.floor(body.quantity) : 0;
  if (!productId || quantity < 1) throw validationError("product_id and quantity >= 1 are required");
  const admin = createAdminClient(c.env);
  const { data: product } = await admin
    .from("products")
    .select("id, price, max_per_order, is_active")
    .eq("id", productId)
    .maybeSingle();
  if (!product || !product.is_active) throw new ApiError(404, "NOT_FOUND", "Product not available");
  if (product.max_per_order && quantity > product.max_per_order) throw validationError("Quantity exceeds the per-order limit");
  const { data, error } = await admin.from("price_offers").insert({
    user_id: user.id,
    product_id: productId,
    quantity,
    unit_price: product.price,
    total: product.price * quantity,
  }).select("id, total, expires_at").single();
  if (error) throw new Error(error.message);
  return c.json({ offer_id: data.id, total: data.total, expires_at: data.expires_at });
});

/** Pays an offer atomically; delivery is handled by the RPC / code queue. */
store.post("/orders", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Store purchases are not enabled yet");
  const { user } = await requireUser(c);
  await requireActivatedProfile(c.env, user.id);
  const body = await c.req.json().catch(() => null);
  const offerId = typeof body?.offer_id === "string" ? body.offer_id : "";
  const pin = typeof body?.pin === "string" ? body.pin : "";
  const idempotencyKey = typeof body?.idempotency_key === "string" ? body.idempotency_key : "";
  const fields = body?.fields && typeof body.fields === "object" ? body.fields : {};
  if (!offerId || !/^\d{6}$/.test(pin) || !idempotencyKey) {
    throw validationError("offer_id, 6-digit pin and idempotency_key are required");
  }
  const admin = createAdminClient(c.env);
  const { data, error } = await admin.rpc("pay_order", {
    p_user_id: user.id,
    p_offer_id: offerId,
    p_pin: pin,
    p_idempotency_key: idempotencyKey,
    p_fields: fields,
  });
  if (error) {
    if (error.message.includes("PIN")) throw validationError("Incorrect PIN");
    if (error.message.includes("EXPIRED")) throw new ApiError(422, "INTENT_EXPIRED", "Offer expired — create a new offer");
    if (error.message.includes("DUPLICATE")) throw new ApiError(409, "DUPLICATE_OPERATION", "This order was already paid");
    if (error.message.includes("INSUFFICIENT")) throw new ApiError(422, "INSUFFICIENT_FUNDS", "Insufficient available balance");
    throw new Error(error.message);
  }
  await logAudit(c.env, user.id, "store.order_paid", "order", data?.order_id ?? "", { idempotency_key: idempotencyKey });
  return c.json(data);
});

store.get("/orders/mine", async (c) => {
  const { user } = await requireUser(c);
  const admin = createAdminClient(c.env);
  const { data } = await admin
    .from("orders")
    .select("id, total, status, created_at, order_items(id, quantity, status, delivered_at)")
    .eq("user_id", user.id)
    .order("created_at", { ascending: false })
    .limit(50);
  return c.json({ orders: data ?? [] });
});

export default store;
