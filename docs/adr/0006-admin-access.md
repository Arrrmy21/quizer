# ADR-0006: Admin access via SSH tunnel and HTTP Basic; HTTPS deferred

**Status**: Accepted
**Date**: 2026-12-22

## Context
A single admin manages questions through the web UI on a DigitalOcean droplet. There is no domain
yet. Plain HTTP over the internet would expose the admin password.

## Options Considered
### Option A: Publish admin-ui on `127.0.0.1` only; access via SSH tunnel; Basic auth in backend
- Pros: free; no public attack surface; encrypted by SSH; no domain needed.
- Cons: requires an SSH session to use the UI.

### Option B: Public HTTPS with Caddy + Let's Encrypt
- Pros: access from any device without SSH.
- Cons: requires a domain; public attack surface.

### Option C: Public plain HTTP + Basic auth
- Pros: simplest.
- Cons: password sent in clear text — unacceptable.

## Decision
Option A now. Spring Security protects `/api/admin/**` with HTTP Basic, single user from env vars
(password stored as an env var, compared via a `PasswordEncoder`). Option B is an optional later
task once a domain exists.

CSRF: the browser caches Basic credentials for `localhost:8080`, so a malicious site could try to
send authenticated requests. Spring Security CSRF tokens are disabled for `/api/admin/**`; instead
the backend rejects admin requests without `X-Requested-With: XMLHttpRequest` (`403`) and request
bodies that are not `application/json` (`415`). A cross-site page cannot set the custom header or a
JSON content type without a CORS preflight, and no CORS is configured, so such requests fail.

## Consequences
- Admin connects with `ssh -L 8080:localhost:8080 user@droplet` and opens `http://localhost:8080`.
- The import script also runs through the tunnel and must send `X-Requested-With: XMLHttpRequest`
  and `Content-Type: application/json`.
