/**
 * Worker environment — Cloudflare bindings and public variables only.
 * No secrets are needed: D1, R2 and Durable Objects are bound by Wrangler,
 * and Cloudflare Access protects the owner. Financial operations stay
 * DISABLED until integration + security review are verified.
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
  /** Cloudflare R2 bucket (waslayn-files) — private documents & proofs. */
  FILES: R2Bucket;
  /** Durable Objects namespace for rate limiting / concurrency. */
  RATE_LIMITER: DurableObjectNamespace;
  /** Cloudflare Email Sending binding (optional until email is enabled). */
  EMAIL?: EmailBinding;
  /** Owner's email — the only account allowed past Cloudflare Access. */
  OWNER_EMAIL: string;
  /** Cloudflare Access application audience tag (aud). */
  ACCESS_AUD: string;
  /** Zero Trust team domain, e.g. "waslayn.cloudflareaccess.com". */
  ACCESS_TEAM_DOMAIN: string;
  /** Public site URL used in verification/reset emails. */
  SITE_URL: string;
  /** "true" to allow real money movement. Default: disabled. */
  FINANCIAL_OPERATIONS_ENABLED?: string;
  /** "true" to accept KYC submissions. Default: enabled. */
  KYC_ENABLED?: string;
  /** "true" to accept new sign-ups. Default: enabled. */
  REGISTRATION_ENABLED?: string;
  APP_ENV?: string; // "development" | "production"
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
