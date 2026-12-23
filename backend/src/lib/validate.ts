/**
 * Pure validation shared by API routes and unit tests.
 * Wallet numbers: WLT-XXXX-XXXX-XXXX (12 digits, leading zeros preserved).
 * Money: whole Iraqi dinars only.
 */
export const WALLET_DIGITS = 12;

export function digitsOnly(raw: string): string {
  return raw.replace(/\D/g, "");
}

export function formatWalletNumber(raw: string): string {
  const digits = digitsOnly(raw).slice(0, WALLET_DIGITS);
  if (!digits) return "";
  return `WLT-${digits.split("").reduce<string[]>((acc, ch, i) => {
    const groupIndex = Math.floor(i / 4);
    if (!acc[groupIndex]) acc[groupIndex] = "";
    acc[groupIndex] += ch;
    return acc;
  }, []).join("-")}`;
}

export function isValidWalletNumber(digits: string): boolean {
  return /^\d{12}$/.test(digits);
}

export function parseAmount(value: unknown): number | null {
  if (typeof value !== "number" || !Number.isInteger(value) || value <= 0) return null;
  if (!Number.isSafeInteger(value)) return null;
  return value;
}

export function isValidEmail(email: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim());
}

export function isTestEmail(email: string): boolean {
  // Test data must never be treated as a real account in production flows.
  return email.trim().toLowerCase().endsWith("@example.invalid");
}

/** Fixed TTL for review intents (transfers, orders). */
export const INTENT_TTL_SECONDS = 120;
export const ORDER_OFFER_TTL_SECONDS = 300;

export function isIntentValid(createdAtIso: string, nowMs: number, ttlSeconds = INTENT_TTL_SECONDS): boolean {
  const created = Date.parse(createdAtIso);
  if (Number.isNaN(created)) return false;
  return nowMs - created < ttlSeconds * 1000;
}
