/**
 * Worker environment — Cloudflare FREE tier only.
 * D1 + SQLite-backed Durable Objects are always bound. R2 and Email Sending
 * are OPTIONAL bindings: when absent, document uploads and email delivery
 * are safely disabled (503 / pending verification) — never bypassed.
 * Financial operations stay DISABLED until integration + security review
 * are verified.
 */
export interface EmailBinding {
  send(message: {
    from: { email: string; name?: string };
    to: string | string[];
    subject: string;
    text?: string;
    html?: string;
  }): Promise<unknown>;
}

export interface Env {
  /** Cloudflare D1 database (waslayn-db). */
  DB: D1Database;
  /** Durable Objects namespace (SQLite-backed) for rate limiting. */
  RATE_LIMITER: DurableObjectNamespace;
  /** OPTIONAL R2 bucket for KYC documents / deposit proofs. */
  FILES?: R2Bucket;
  /** OPTIONAL Cloudflare Email Sending binding. */
  EMAIL?: EmailBinding;
  /**
   * ONE-TIME owner enrollment secret, set ONLY as a Cloudflare Worker secret
   * (`npx wrangler secret put OWNER_ENROLLMENT_SECRET`). Never put it in
   * wrangler.toml, Git, or chat. Ownership is granted exclusively through
   * POST /admin/auth/owner-enroll (secret + mandatory TOTP), never by email
   * matching. The secret is consumed on first use and should then be deleted.
   */
  OWNER_ENROLLMENT_SECRET?: string;
  /** Public site URL used in verification/reset emails (when email exists). */
  SITE_URL: string;
  /** "true" to allow real money movement. Default: disabled. */
  FINANCIAL_OPERATIONS_ENABLED?: string;
  /** "true" to accept KYC submissions. Default: enabled. */
  KYC_ENABLED?: string;
  /** "true" to accept new sign-ups. Default: enabled. */
  REGISTRATION_ENABLED?: string;
  APP_ENV?: string;
}

export function isFinancialEnabled(env: Env): boolean {
  return env.FINANCIAL_OPERATIONS_ENABLED === "true";
}

export function isKycEnabled(env: Env): boolean {
  return env.KYC_ENABLED !== "false";
}

export function isRegistrationEnabled(env: Env): boolean {
  return env.REGISTRATION_ENABLED !== "false";
}
