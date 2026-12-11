# 3. Authentication through an external identity provider

- Status: Accepted; amended by [ADR 0010](0010-identity-and-access.md) (groups and permissions in mySFA) and
  [ADR 0017](0017-integrations.md) (machine clients must be registered in mySFA)
- Date: 2026-12-08

## Context

The API has no authentication: every read, write, delete and the paid AI endpoint are public.
The legacy `users` table stores logins and password hashes. Clients will be a web SPA, a mobile
app for field reps and third-party integrations.

## Decision

- mySFA is an **OAuth2 resource server** and validates **JWT** access tokens from an external
  OpenID Connect provider. It stores **no passwords**. Keycloak runs in `compose.yaml` for local
  development with an exported realm. Production may use any OIDC provider.
- Roles: `ADMIN`, `SALES_MANAGER`, `SALES_REP`, and `INTEGRATION` (client-credentials, for third
  parties).
- Authorization happens in the application layer: method security per use case, plus **row
  scoping** (reps see their own accounts and visits; managers see their team or territory).
  A resource outside the caller's scope returns 404, not 403, so its existence is not revealed.
- The `identity` context mirrors a profile (subject, name, team, territory) on first login.
- CORS is an explicit allowlist from configuration. Actuator `health` is public and everything
  else requires `ADMIN`. The AI endpoint requires authentication and is rate limited.

## Consequences

Password storage, reset flows and MFA are the identity provider's job. Every endpoint test must
cover 401 (no token), 403 (wrong role) and the scoped 404.
