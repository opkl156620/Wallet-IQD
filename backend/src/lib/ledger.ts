/**
 * Pure financial rules. The server (Postgres RPC) is the authority;
 * these helpers mirror the rules for pre-checks and tests.
 */

export type FeeRule =
  | { kind: "zero" }
  | { kind: "fixed"; amount: number }
  | { kind: "percent"; percent: number }; // e.g. 1.5 = 1.5%, integer dinars, round half up

export function calculateFee(rule: FeeRule, amount: number): number {
  switch (rule.kind) {
    case "zero":
      return 0;
    case "fixed":
      return rule.amount;
    case "percent": {
      if (!Number.isFinite(rule.percent) || rule.percent < 0 || rule.percent >= 100) {
        throw new Error("Invalid percent fee rule");
      }
      return Math.floor((amount * rule.percent) / 100 + 0.5);
    }
  }
}

export interface TransferCheck {
  available: number;
  reserved: number;
  amount: number;
  fee: number;
}

export type TransferCheckResult =
  | { ok: true; expectedAvailableAfter: number }
  | { ok: false; reason: "insufficient" };

/** Availability is checked against available only — reserved is never spendable. */
export function checkTransfer(c: TransferCheck): TransferCheckResult {
  if (c.amount + c.fee > c.available) return { ok: false, reason: "insufficient" };
  return { ok: true, expectedAvailableAfter: c.available - c.amount - c.fee };
}

/** A double-entry posting always debits and credits the same total. */
export function assertBalanced(entries: Array<{ debit: number; credit: number }>): boolean {
  const debits = entries.reduce((sum, e) => sum + e.debit, 0);
  const credits = entries.reduce((sum, e) => sum + e.credit, 0);
  return debits === credits && debits > 0;
}

export function formatIqd(amount: number): string {
  const negative = amount < 0;
  let digits = String(Math.abs(amount));
  let grouped = "";
  while (digits.length > 3) {
    grouped = "," + digits.slice(-3) + grouped;
    digits = digits.slice(0, -3);
  }
  return (negative ? "-" : "") + digits + grouped;
}
