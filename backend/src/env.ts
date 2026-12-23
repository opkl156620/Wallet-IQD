/**
 * Worker environment. Secrets are bound by Wrangler / Cloudflare dashboard
 * only — never committed, never sent to the APK.
 *
 * Financial operations stay DISABLED until integration + security review
 * are verified. Set FINANCIAL_OPERATIONS_ENABLED="true" only after that.
 */
export interface Env {
  SUPABASE_URL: string;
  SUPABASE_ANON_KEY: string;
  /** service_role key — server-side only, bypasses RLS. */
  SUPABASE_SERVICE_ROLE_KEY: string;
  /** Owner's fixed Supabase user id (bound before first use). */
  OWNER_USER_ID: string;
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
