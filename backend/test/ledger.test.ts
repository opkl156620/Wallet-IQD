import { describe, expect, it } from "vitest";
import { assertBalanced, calculateFee, checkTransfer, formatIqd } from "../src/lib/ledger";
import { formatWalletNumber, isIntentValid, isValidWalletNumber } from "../src/lib/validate";

describe("fees", () => {
  it("zero fee", () => expect(calculateFee({ kind: "zero" }, 100_000)).toBe(0));
  it("fixed fee", () => expect(calculateFee({ kind: "fixed", amount: 500 }, 70_000)).toBe(500));
  it("percent fee rounds half up", () => {
    expect(calculateFee({ kind: "percent", percent: 1.5 }, 10_000)).toBe(150);
    expect(calculateFee({ kind: "percent", percent: 1 }, 1050)).toBe(11);
  });
  it("rejects percent >= 100", () => expect(() => calculateFee({ kind: "percent", percent: 100 }, 1)).toThrow());
});

describe("transfer availability", () => {
  it("25000 from 100000 available is fine", () => {
    expect(checkTransfer({ available: 100_000, reserved: 20_000, amount: 25_000, fee: 0 }))
      .toEqual({ ok: true, expectedAvailableAfter: 75_000 });
  });
  it("110000 exceeds available even though total is 120000", () => {
    expect(checkTransfer({ available: 100_000, reserved: 20_000, amount: 110_000, fee: 0 }).ok).toBe(false);
  });
  it("fee counts against availability", () => {
    expect(checkTransfer({ available: 100_000, reserved: 0, amount: 99_901, fee: 100 }).ok).toBe(false);
    expect(checkTransfer({ available: 100_000, reserved: 0, amount: 99_900, fee: 100 }).ok).toBe(true);
  });
});

describe("ledger", () => {
  it("balanced postings", () => {
    expect(assertBalanced([{ debit: 25_000, credit: 0 }, { debit: 0, credit: 25_000 }])).toBe(true);
    expect(assertBalanced([{ debit: 25_000, credit: 0 }, { debit: 0, credit: 24_999 }])).toBe(false);
  });
  it("formats dinars", () => {
    expect(formatIqd(100_000)).toBe("100,000");
    expect(formatIqd(1_234_567)).toBe("1,234,567");
  });
});

describe("wallet numbers", () => {
  it("12 digits, leading zeros preserved", () => {
    expect(formatWalletNumber("011023047788")).toBe("WLT-0110-2304-7788");
    expect(isValidWalletNumber("011023047788")).toBe(true);
    expect(isValidWalletNumber("01102304778")).toBe(false);
  });
  it("intent expires at 120s", () => {
    const created = new Date("2026-01-01T00:00:00Z").toISOString();
    expect(isIntentValid(created, Date.parse(created) + 119_999)).toBe(true);
    expect(isIntentValid(created, Date.parse(created) + 120_000)).toBe(false);
  });
});
