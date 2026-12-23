import { Hono } from "hono";
import type { Env } from "./env";
import { ApiError } from "./lib/errors";
import auth from "./routes/auth";
import profile from "./routes/profile";
import wallet from "./routes/wallet";
import transfers from "./routes/transfers";
import deposits from "./routes/deposits";
import withdrawals from "./routes/withdrawals";
import store from "./routes/store";
import misc from "./routes/misc";
import activation from "./routes/activation";
import admin from "./routes/admin";
import adminAuth from "./routes/adminAuth";

export { RateLimiter } from "./durable/rateLimiter";

const app = new Hono<{ Bindings: Env }>();

app.onError((err, c) => {
  if (err instanceof ApiError) {
    return c.json(err.toJSON(), err.status as 400 | 401 | 403 | 404 | 409 | 422 | 429 | 500 | 503);
  }
  console.error("unhandled", err);
  return c.json({ error: { code: "INTERNAL_ERROR", message: "Internal server error" } }, 500);
});

app.get("/", (c) => c.json({ service: "waslayn-api", version: "1.0.0", backend: "cloudflare" }));
app.get("/health", (c) => c.json({ ok: true, financial_enabled: c.env.FINANCIAL_OPERATIONS_ENABLED === "true" }));

app.route("/auth", auth);
app.route("/profile", profile);
app.route("/wallet", wallet);
app.route("/transfers", transfers);
app.route("/deposits", deposits);
app.route("/withdrawals", withdrawals);
app.route("/store", store);
app.route("/activation", activation);
app.route("/api", misc);
app.route("/admin/auth", adminAuth);
app.route("/admin", admin);

app.notFound((c) => c.json({ error: { code: "NOT_FOUND", message: "Route not found" } }, 404));

export default app;
