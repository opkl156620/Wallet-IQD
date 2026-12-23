/**
 * Verify Cloudflare Access JWTs (Cf-Access-Jwt-Assertion) for the
 * owner-only admin API. Signature is checked against the Zero Trust team's
 * JWKS with RS256; exp, iss and aud are validated. MFA is enforced by the
 * Access policy itself (identity provider + additional auth factor).
 */

interface JwkKey {
  kid: string;
  kty: string;
  n?: string;
  e?: string;
  use?: string;
  alg?: string;
}

interface AccessClaims {
  aud: string | string[];
  exp: number;
  iss: string;
  email: string;
  [key: string]: unknown;
}

let cachedJwks: { keys: JwkKey[]; fetchedAt: number } | null = null;

async function loadJwks(teamDomain: string): Promise<JwkKey[]> {
  if (cachedJwks && Date.now() - cachedJwks.fetchedAt < 10 * 60_000) return cachedJwks.keys;
  const res = await fetch(`https://${teamDomain}/cdn-cgi/access/certs`);
  if (!res.ok) throw new Error("Access JWKS fetch failed");
  const json = (await res.json()) as { keys: JwkKey[] };
  cachedJwks = { keys: json.keys, fetchedAt: Date.now() };
  return json.keys;
}

function base64UrlToBytes(value: string): Uint8Array {
  const padded = value.replace(/-/g, "+").replace(/_/g, "/").padEnd(
    value.length + ((4 - (value.length % 4)) % 4),
    "=",
  );
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

export async function verifyAccessJwt(
  token: string,
  teamDomain: string,
  expectedAud: string,
): Promise<AccessClaims> {
  const parts = token.split(".");
  if (parts.length !== 3) throw new Error("Malformed Access JWT");
  const [headerB64, payloadB64, signatureB64] = parts as [string, string, string];
  const header = JSON.parse(new TextDecoder().decode(base64UrlToBytes(headerB64))) as {
    alg: string;
    kid: string;
  };
  if (header.alg !== "RS256" || !header.kid) throw new Error("Unsupported Access JWT header");
  const keys = await loadJwks(teamDomain);
  const jwk = keys.find((k) => k.kid === header.kid && k.kty === "RSA");
  if (!jwk) throw new Error("Access signing key not found");

  const key = await crypto.subtle.importKey(
    "jwk",
    { ...jwk, alg: "RS256", ext: true } as JsonWebKey,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"],
  );
  const valid = await crypto.subtle.verify(
    { name: "RSASSA-PKCS1-v1_5" },
    key,
    base64UrlToBytes(signatureB64),
    new TextEncoder().encode(`${headerB64}.${payloadB64}`),
  );
  if (!valid) throw new Error("Access JWT signature invalid");

  const claims = JSON.parse(new TextDecoder().decode(base64UrlToBytes(payloadB64))) as AccessClaims;
  if (claims.exp * 1000 <= Date.now()) throw new Error("Access JWT expired");
  if (!claims.iss.includes(teamDomain)) throw new Error("Access JWT issuer mismatch");
  const auds = Array.isArray(claims.aud) ? claims.aud : [claims.aud];
  if (!auds.includes(expectedAud)) throw new Error("Access JWT audience mismatch");
  if (!claims.email) throw new Error("Access JWT has no email");
  return claims;
}
