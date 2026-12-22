# ADR-0001: Backend owns question data; bot is an API client

**Status**: Accepted
**Date**: 2026-12-22

## Context
The system has an admin backend with a web UI and a Telegram bot. Both need questions and topics.
The bot also needs per-user settings and a scheduler. We need to decide how the bot gets question
data and who owns which tables.

## Options Considered
### Option A: Bot calls backend internal REST API; bot owns its own schema
- Pros: single owner of question data and invariants; bot decoupled from question schema; import
  script and bot use the same backend logic; services deploy independently.
- Cons: extra internal API and HTTP client; bot depends on backend availability.

### Option B: Both services share the same tables
- Pros: least code.
- Cons: schema coupling — a change in question tables can silently break the bot; two services
  running migrations on the same tables.

### Option C: Modular monolith
- Pros: fastest to build, one deploy unit.
- Cons: bot is not a separate service (explicit requirement); bot crash/restart affects admin.

## Decision
Option A. The backend is the only component that reads/writes `quiz` schema tables. The bot owns
the `bot` schema and references topics only by ID. Both schemas live in one Postgres instance.

## Consequences
- Backend exposes `/internal/*` endpoints that are reachable only on the Compose network.
- Bot must handle backend unavailability (retry daily sends, friendly error on answer).
- No cross-schema foreign keys; deleted topic IDs in subscriber selections are ignored.
