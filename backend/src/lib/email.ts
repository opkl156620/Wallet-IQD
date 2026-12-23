import type { Env } from "../env";

/**
 * Send transactional email via Cloudflare Email Sending (when bound).
 * Returns false when email is not configured — callers must then keep the
 * action safe (account stays unverified) and never leak the token.
 */
export async function sendEmail(
  env: Env,
  to: string,
  subject: string,
  text: string,
  fromEmail = "no-reply@waslayn.com",
): Promise<boolean> {
  if (!env.EMAIL) return false;
  try {
    await env.EMAIL.send({ from: { email: fromEmail, name: "WASLAYN" }, to, subject, text });
    return true;
  } catch (error) {
    console.error("email send failed", { to, subject, error });
    return false;
  }
}
