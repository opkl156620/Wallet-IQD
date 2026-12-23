import { describe, expect, it } from "vitest";
import { hashSecret, verifySecret, hashToken, newToken } from "../src/lib/password";

describe("password hashing", () => {
  it("round-trips and rejects wrong passwords", async () => {
    const stored = await hashSecret("correct horse battery staple");
    expect(await verifySecret("correct horse battery staple", stored)).toBe(true);
    expect(await verifySecret("wrong", stored)).toBe(false);
  });
  it("produces unique salts", async () => {
    expect(await hashSecret("same")).not.toBe(await hashSecret("same"));
  });
  it("tokens are unique and hashed deterministically", async () => {
    const a = newToken(); const b = newToken();
    expect(a).not.toBe(b);
    expect(await hashToken(a)).toBe(await hashToken(a));
    expect(await hashToken(a)).not.toBe(a);
  });
});
