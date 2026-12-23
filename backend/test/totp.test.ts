import { describe, expect, it } from "vitest";
import { base32Decode, totpCode, verifyTotp } from "../src/lib/totp";

// RFC 6238 test secret: ASCII "12345678901234567890"
const SECRET_B32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

describe("TOTP (RFC 6238)", () => {
  it("matches RFC 6238 SHA-1 vectors", async () => {
    expect(base32Decode(SECRET_B32).toString()).toBeDefined();
    // T=59s -> counter 1 -> 94287082 (8 digits); 6-digit code is the tail.
    const code = await totpCode(SECRET_B32, 59_000);
    expect(code).toBe("287082");
    // T=1111111109 -> counter 37037036 -> 07081804
    expect(await totpCode(SECRET_B32, 1_111_111_109_000)).toBe("081804");
  });
  it("verifies current step and rejects wrong codes", async () => {
    const code = await totpCode(SECRET_B32, 59_000);
    expect(await verifyTotp(SECRET_B32, code, 59_000)).toBe(true);
    expect(await verifyTotp(SECRET_B32, "000000", 59_000)).toBe(false);
  });
});
