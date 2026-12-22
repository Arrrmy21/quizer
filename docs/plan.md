# Implementation Plan

Each task is about 1–3 hours of agent work and ends with one commit `[NNN] <subject>`.
A task is done only when its tests and linters pass.

## Tasks

| ID | Title | Service/Language | Dependencies | Status |
|----|-------|-----------------|--------------|--------|
| 001 | Repo setup: AGENTS.md and CLAUDE.md | — | — | done |
| 002 | Walking skeleton | all | 001 | done |
| 003 | Admin security and error handling | backend (Java) | 002 | done |
| 004 | Topic tree | backend (Java) | 003 | done |
| 005 | Questions CRUD | backend (Java) | 004 | done |
| 006 | Bulk import | backend (Java) | 005 | done |
| 007 | Internal API | backend (Java) | 005 | done |
| 008 | Admin UI: topic tree screen | admin-ui (React) | 004 | done |
| 009 | Admin UI: question screens | admin-ui (React) | 005, 008 | done |
| 010 | Bot: subscribers and onboarding | bot (Java) | 002 | done |
| 011 | Bot: topic selection | bot (Java) | 007, 010 | done |
| 012 | Bot: daily scheduler | bot (Java) | 011 | done |
| 013 | Bot: answer handling | bot (Java) | 012 | todo |
| 014 | Deployment hardening and README | all | 009, 013 | todo |
| 015 | (Optional) HTTPS with Caddy | infra | 014 | todo |

### Task 001: Repo setup
**Service**: —
**Description**: Generate project `AGENTS.md` from `docs/architecture.md` and project `CLAUDE.md`
referencing it. Extend `.gitignore` for Maven, Node and `.env`. Commit `docs/`.
**Acceptance criteria**:
- [x] `AGENTS.md` exists with build/test/lint commands, layer boundaries, prohibitions
- [x] `CLAUDE.md` exists and includes `@AGENTS.md`
- [x] `.gitignore` ignores `target/`, `node_modules/`, `dist/`, `.env`

### Task 002: Walking skeleton
**Service**: backend, bot, admin-ui, postgres
**Dependencies**: 001
**Description**: Minimal end-to-end flow runnable with Docker Compose. Confirm exact versions
(Spring Boot 4.x, TelegramBots, Java 25 images) before writing code.
**Acceptance criteria**:
- [x] `backend/`: Spring Boot app, Flyway on schema `quiz` (first migration arrives in 004), `GET /api/admin/ping` returns `{"status":"ok"}`, actuator health, one integration test (Testcontainers)
- [x] `admin-ui/`: Vite + React + TypeScript app showing the ping result; nginx serves it and proxies `/api/` to backend
- [x] `bot/`: Spring Boot app with TelegramBots long polling; replies "Hello" to `/start`; Flyway with schema `bot`
- [x] `postgres` init script creates roles `quiz_app`, `bot_app` and schemas `quiz`, `bot` with per-schema grants
- [x] `docker-compose.yml` with 4 services; only admin-ui published on `127.0.0.1:8080`; `.env.example` committed
- [x] `docker compose up --build` starts all services; `http://localhost:8080` shows the ping result; bot answers `/start` (live Telegram reply not yet verified — needs a real token)

### Task 003: Admin security and error handling
**Service**: backend (Java)
**Dependencies**: 002
**Description**: Protect the admin API as described in ADR-0006 and set up uniform error responses.
**Acceptance criteria**:
- [x] `/api/admin/**` requires HTTP Basic with credentials from `ADMIN_USERNAME`/`ADMIN_PASSWORD`
- [x] Admin requests without `X-Requested-With: XMLHttpRequest` → `403`; non-JSON bodies → `415`
- [x] `/internal/**` and `/actuator/health` are open
- [x] Global handler returns RFC 9457 Problem Details for 400 (with field errors), 404, 409
- [x] Tests cover 401, 403, 415 and a successful authenticated request

### Task 004: Topic tree
**Service**: backend (Java)
**Dependencies**: 003
**Acceptance criteria**:
- [x] Migration for `quiz.topic` (self-referencing, unique `(parent_id, name)` with `NULLS NOT DISTINCT`)
- [x] `GET/POST/PUT/DELETE /api/admin/topics` per architecture.md (`questionCount` is added in 005 together with the question table)
- [x] Names trimmed, non-blank, no `/`; duplicate name under same parent → `409`
- [x] Move under itself or a descendant → `400`; delete non-empty topic → `409`
- [x] Integration tests for every rule above

### Task 005: Questions CRUD
**Service**: backend (Java)
**Dependencies**: 004
**Acceptance criteria**:
- [x] Migrations for `quiz.question` and `quiz.answer_option` (cascade delete)
- [x] `GET` (paged, filters `topicId`, `includeDescendants`, `q`), `GET {id}`, `POST`, `PUT`, `DELETE` per architecture.md
- [x] Validation: non-blank text/explanation/options, 3–4 options, exactly one correct, existing topic
- [x] `version` (JPA `@Version` column) changes on every update
- [x] Topic tree `questionCount` and topic delete `409` take questions into account
- [x] Integration tests for validation, paging/filtering, version change

### Task 006: Bulk import
**Service**: backend (Java)
**Dependencies**: 005
**Acceptance criteria**:
- [x] `POST /api/admin/questions/import` accepts a JSON array per architecture.md
- [x] Missing topics along `topicPath` are created (segments trimmed, exact match)
- [x] Items with existing trimmed text in the same topic are skipped
- [x] Each item validated and saved independently; response `{created, skipped, errors:[{index, message}]}`
- [x] Re-running the same import creates nothing new (test)

### Task 007: Internal API
**Service**: backend (Java)
**Dependencies**: 005
**Acceptance criteria**:
- [x] `GET /internal/topics` returns the tree
- [x] `GET /internal/questions/random?topicIds=` picks a random question from the given subtrees (recursive CTE); unknown IDs ignored; `404` if none
- [x] `GET /internal/questions/{id}` returns `id, version, text, explanation, options[{position, text, correct}]`
- [x] Integration tests, including subtree inclusion and empty result

### Task 008: Admin UI — topic tree screen
**Service**: admin-ui (React)
**Dependencies**: 004
**Acceptance criteria**:
- [x] API client sends `X-Requested-With` and JSON content type; Basic auth handled by the browser
- [x] Tree view with add child/root, rename, move (choose new parent), delete
- [x] Problem Details errors shown to the user (e.g. 409 on delete)
- [x] Vitest tests for the API client and tree component; `npm run lint` (oxlint) passes; `npm run build` passes

### Task 009: Admin UI — question screens
**Service**: admin-ui (React)
**Dependencies**: 005, 008
**Acceptance criteria**:
- [x] Question list with topic filter (incl. descendants), text search, paging
- [x] Create/edit form: topic picker, Markdown text and explanation with live preview, 3–4 options with one correct
- [x] Client-side validation mirrors backend rules; server errors shown per field
- [x] Delete with confirmation
- [x] Vitest tests for form validation; lint (oxlint) and build pass

### Task 010: Bot — subscribers and onboarding
**Service**: bot (Java)
**Dependencies**: 002
**Acceptance criteria**:
- [x] Migration for `bot.subscriber` and `bot.subscriber_topic`
- [x] State machine per architecture.md "Subscriber lifecycle": `/start` → time zone (buttons + IANA text) → time (`HH:mm`) → topics step placeholder handled in 011
- [x] `/settings` changes time zone or time and returns to `IDLE`; `/stop` deletes the subscriber
- [x] `next_send_at` computed with an injected `Clock`, correct across DST (unit tests)
- [x] Telegram client behind an interface; handlers unit-tested without Telegram

### Task 011: Bot — topic selection
**Service**: bot (Java)
**Dependencies**: 007, 010
**Acceptance criteria**:
- [x] Backend client (`RestClient`, connect 2 s / read 5 s timeouts) for internal API
- [x] Inline keyboard: navigate tree, toggle nodes (✓), back, "Done"
- [x] "Done" requires ≥ 1 topic; finishing onboarding sets `active = true` and `next_send_at`
- [x] `/topics` reopens selection; backend down → "Try again in a moment", state unchanged
- [x] Tests with a mocked backend (e.g. MockRestServiceServer)

### Task 012: Bot — daily scheduler
**Service**: bot (Java)
**Dependencies**: 011
**Acceptance criteria**:
- [x] Job every minute processes `active AND next_send_at <= now()`
- [x] Markdown → Telegram HTML via `commonmark-java` (supported tags only, rest escaped)
- [x] Message: question text + shuffled options A–D; buttons `A`–`D` with callback `a:{qid}:{ver}:{order}:{chosen}`
- [x] Error handling per ADR-0003 (abort tick on backend error, delete on 403/chat not found, retry on other errors, advance on no questions)
- [x] Unit tests for renderer and each error branch

### Task 013: Bot — answer handling
**Service**: bot (Java)
**Dependencies**: 012
**Acceptance criteria**:
- [ ] Callback `a:{qid}:{ver}:{order}:{chosen}` parsed; question fetched; `404` → "This question was removed"; version mismatch → "This question was changed"
- [ ] Message edited to mark chosen/correct option and add explanation if ≤ 4096 chars, else follow-up message
- [ ] Repeated taps on the same message handled gracefully
- [ ] Backend down → callback answered with "Try again in a moment"
- [ ] Unit tests for each branch

### Task 014: Deployment hardening and README
**Service**: all
**Dependencies**: 009, 013
**Acceptance criteria**:
- [ ] Compose: `mem_limit`s, `-XX:MaxRAMPercentage=75`, healthchecks with tools present in images, `depends_on` with `service_healthy`, `restart: unless-stopped`
- [ ] nginx: `resolver 127.0.0.11` + variable `proxy_pass`, `client_max_body_size 20m`, SPA fallback
- [ ] README: local run, droplet setup (≥ 2 GB + swap), SSH tunnel, deploy command, backups/`pg_dump`, separate dev bot token, import script headers
- [ ] Full stack verified with `docker compose up --build`

### Task 015: (Optional) HTTPS with Caddy
**Service**: infra
**Dependencies**: 014
**Description**: Only once a domain exists. Add Caddy reverse proxy with automatic Let's Encrypt.
**Acceptance criteria**:
- [ ] Caddy service in compose, admin UI reachable via `https://<domain>`
- [ ] README updated
