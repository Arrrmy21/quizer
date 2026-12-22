# AGENTS.md

<!-- Generated from docs/architecture.md. This file is loaded by all agents and skills via CLAUDE.md. -->

## Project
Quizer: interview-prep quiz system — Spring Boot backend + React admin panel for managing questions,
and a Telegram bot that sends each subscriber one random question per day. Runs in Docker Compose.

Docs: `docs/requirements.md`, `docs/architecture.md`, `docs/adr/`, `docs/plan.md`.

## Commands
```bash
# Backend (run in backend/)
./mvnw compile                 # build
./mvnw verify                  # tests (Testcontainers: Docker must be running)
./mvnw spotless:check          # lint/format check  (spotless:apply to fix)

# Bot (run in bot/) — same commands as backend
./mvnw verify
./mvnw spotless:check

# Admin UI (run in admin-ui/)
npm ci
npm run build                  # type-check + production build
npm run lint                   # ESLint
npm test                       # Vitest

# Whole stack (repo root; needs .env, see .env.example)
docker compose up -d --build
docker compose logs -f <service>
```

## Architecture
- `backend/` (Java 25, Spring Boot 4) — sole owner of topics/questions (schema `quiz`); admin API `/api/admin/**` (HTTP Basic) and internal API `/internal/**` (Compose network only).
- `bot/` (Java 25, Spring Boot 4, TelegramBots long polling) — subscribers (schema `bot`), onboarding dialog, daily scheduler, answer handling; reads questions only via backend `/internal/**`.
- `admin-ui/` (React + Vite + TypeScript, nginx) — admin web UI; nginx proxies `/api/` to backend; the only published port, `127.0.0.1:8080`.
- `postgres` (PostgreSQL 17) — one database, schemas `quiz` (role `quiz_app`) and `bot` (role `bot_app`).

## Layer Boundaries
- Controllers call services, never repositories directly.
- Services hold business rules and call repositories and other services.
- Repositories do data access only; no business logic.
- Telegram API access in the bot goes through a small client interface; handlers never call the library directly.
- The bot never reads or writes the `quiz` schema; it gets question data only from the backend internal API.
- The backend never reads or writes the `bot` schema.
- admin-ui talks only to `/api/admin/**`; `/internal/**` is never proxied by nginx.

## Prohibitions
Do not, without asking first:
- Change the DB schema in ways not described in `docs/architecture.md` (add an ADR for significant changes).
- Change API contracts without updating `docs/architecture.md`.
- Add dependencies or change dependency versions.
- Publish any port other than admin-ui on `127.0.0.1:8080`, or proxy `/internal/**`.
- Commit `.env` or any secret; hardcode credentials or bot tokens.
- Edit applied Flyway migrations — add a new migration instead.

## Conventions
- Java: package by feature (`com.quizer.<service>.<feature>`), constructor injection only, records for DTOs.
- Validation with Bean Validation on controller inputs plus service-level invariants.
- Errors: `@RestControllerAdvice` returning RFC 9457 `ProblemDetail`; 400 with field errors, 404, 409.
- Config: `application.yml` + `@ConfigurationProperties`; secrets only from environment variables.
- Time: inject `java.time.Clock`; never call `Instant.now()`/`LocalDateTime.now()` directly in logic.
- Logging: SLF4J; never log tokens, passwords or full request bodies.
- Migrations: Flyway, one migration set per service, `V<n>__<description>.sql`.
- Tests: JUnit 5 + AssertJ + Mockito; Testcontainers Postgres for persistence/integration tests; `@WebMvcTest` for controllers.
- UI: TypeScript strict mode; API client adds `X-Requested-With: XMLHttpRequest` and JSON content type; tests with Vitest.
- Commits: `[NNN] Imperative subject` matching the task ID in `docs/plan.md`.
