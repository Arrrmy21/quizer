# ADR-0002: Tech stack and repository layout

**Status**: Accepted
**Date**: 2026-12-22

## Context
The admin requested Java for the backend and bot, and React for the admin panel. Everything runs
in Docker on a single small VPS. One developer maintains it.

## Options Considered
### Option A: Java 25 (LTS) + Spring Boot 4 + Maven; PostgreSQL 17; React + Vite + TypeScript; monorepo
- Pros: current LTS Java and Spring generation; Maven is the most common Java build tool;
  Postgres supports recursive CTEs and `NULLS NOT DISTINCT`; Vite is the standard React tooling;
  one repo with one `docker-compose.yml`.
- Cons: Spring Boot 4 is newer — some third-party starters may lag (mitigated by ADR-0004).

### Option B: Java 21 + Spring Boot 3.x + Gradle
- Pros: very mature ecosystem.
- Cons: Spring Boot 3.x approaching end of OSS support; Gradle adds build-script complexity.

## Decision
Option A. Layout: `backend/` (Maven project), `bot/` (Maven project), `admin-ui/` (Vite project),
`docker-compose.yml` and `.env.example` at the root. Exact patch versions are pinned when each
project is created. Tests: JUnit 5 + Testcontainers (Postgres) for Java, Vitest for the UI.
Flyway for migrations, one migration set per service.

## Consequences
- Running Java tests requires Docker (Testcontainers).
- Backend and bot are independent Maven projects (no shared module) — the bot has its own DTOs for
  the internal API.
