import { Hono } from "hono";
import type { Env } from "../env";
import { requireActivatedProfile, requireUser } from "../lib/auth";
import { first, query, run } from "../lib/d1";
import { ApiError, featureDisabled, validationError } from "../lib/errors";
import { isFinancialEnabled, logAudit } from "../lib/index";
import { payOrder, FinanceError } from "../lib/finance";
import { newId, nowIso, isoPlusSeconds } from "../lib/password";

const store = new Hono<{ Bindings: Env }>();

store.get("/catalog", async (c) => {
  await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, title_ar, title_en, type, price, currency, category, image_path, is_active, sort_order FROM products WHERE is_active = 1 ORDER BY sort_order",
  );
  return c.json({ products: rows });
});

store.get("/products/:id", async (c) => {
  await requireUser(c);
  const row = await first<Record<string, unknown>>(c.env.DB, "SELECT * FROM products WHERE id = ? AND is_active = 1", [c.req.param("id")]);
  if (!row) throw new ApiError(404, "NOT_FOUND", "Product not found");
  return c.json({ product: row });
});

store.post("/offers", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Store purchases are not enabled yet");
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const body = await c.req.json().catch(() => null);
  const productId = typeof body?.product_id === "string" ? body.product_id : "";
  const quantity = typeof body?.quantity === "number" ? Math.floor(body.quantity) : 0;
  if (!productId || quantity < 1) throw validationError("product_id and quantity >= 1 are required");
  const product = await first<{ id: string; price: number; max_per_order: number | null; is_active: number }>(
    c.env.DB, "SELECT id, price, max_per_order, is_active FROM products WHERE id = ?", [productId],
  );
  if (!product || !product.is_active) throw new ApiError(404, "NOT_FOUND", "Product not available");
  if (product.max_per_order != null && quantity > product.max_per_order) throw validationError("Quantity exceeds the per-order limit");
  const id = newId();
  const total = product.price * quantity;
  await run(
    c.env.DB,
    "INSERT INTO price_offers (id, user_id, product_id, quantity, unit_price, total, expires_at, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'open', ?)",
    [id, userId, productId, quantity, product.price, total, isoPlusSeconds(300), nowIso()],
  );
  return c.json({ offer_id: id, total, expires_at: isoPlusSeconds(300) });
});

store.post("/orders", async (c) => {
  if (!isFinancialEnabled(c.env)) throw featureDisabled("Store purchases are not enabled yet");
  const { userId } = await requireUser(c);
  await requireActivatedProfile(c.env, userId);
  const body = await c.req.json().catch(() => null);
  const offerId = typeof body?.offer_id === "string" ? body.offer_id : "";
  const pin = typeof body?.pin === "string" ? body.pin : "";
  const idempotencyKey = typeof body?.idempotency_key === "string" ? body.idempotency_key : "";
  const fields = body?.fields && typeof body.fields === "object" ? (body.fields as Record<string, unknown>) : {};
  if (!offerId || !/^\d{6}$/.test(pin) || !idempotencyKey) {
    throw validationError("offer_id, 6-digit pin and idempotency_key are required");
  }
  try {
    const result = await payOrder(c.env.DB, { userId, offerId, pin, idempotencyKey, fields });
    await logAudit(c.env, userId, "store.order_paid", "order", result.order_id, { idempotency_key: idempotencyKey });
    return c.json(result);
  } catch (error) {
    if (error instanceof FinanceError) {
      if (error.code === "PIN") throw validationError("Incorrect PIN");
      if (error.code === "EXPIRED") throw new ApiError(422, "INTENT_EXPIRED", "Offer expired — create a new offer");
      if (error.code === "DUPLICATE") throw new ApiError(409, "DUPLICATE_OPERATION", "This order was already paid");
      if (error.code === "INSUFFICIENT") throw new ApiError(422, "INSUFFICIENT_FUNDS", "Insufficient available balance");
      throw new ApiError(409, "INVALID_STATE", error.message);
    }
    throw error;
  }
});

store.get("/orders/mine", async (c) => {
  const { userId } = await requireUser(c);
  const rows = await query(
    c.env.DB,
    "SELECT id, total, status, created_at FROM orders WHERE user_id = ? ORDER BY created_at DESC LIMIT 50",
    [userId],
  );
  return c.json({ orders: rows });
});

export default store;
