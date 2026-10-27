# 0002. RS256 JWTs verified locally through JWKS

- Status: Accepted
- Date: 2026-05-19

## Context

The prototype signed tokens with a shared HMAC secret copied into every service, so any service could mint tokens
and rotating the secret meant redeploying everything.

## Decision

identity-service signs short-lived access tokens (15 minutes) with an RSA private key and publishes the public keys at
`/.well-known/jwks.json`. The gateway and every service verify tokens locally with the public key (Spring Security
resource server), caching the key set. Refresh tokens are opaque random values stored hashed, rotated on every use,
with reuse detection that revokes the whole token family.

## Consequences

- Only identity-service can issue tokens; a compromised downstream service cannot forge them.
- Keys can rotate without redeploys (publish the new key in JWKS, then start signing with it, using `kid`).
- No per-request call to identity-service; verification is a local signature check.
- Access tokens cannot be revoked instantly, so they are kept short-lived; logout revokes the refresh family.
