# Architecture

## Overview
Quizer consists of three application containers plus PostgreSQL, run with Docker Compose on a single
DigitalOcean droplet. The **backend** (Spring Boot) is the sole owner of topics and questions and
exposes an authenticated admin API plus an internal API. The **admin-ui** (React, served by nginx)
is the admin's web interface and the only published port (bound to `127.0.0.1`, reached via SSH
tunnel); it proxies `/api/*` to the backend. The **bot** (Spring Boot) talks to Telegram via long
polling, owns subscriber settings in its own schema, runs the daily scheduler, and fetches
questions from the backend's internal API. See [ADR-0001](adr/0001-service-decomposition.md).

## Components

```mermaid
graph LR
  Admin((Admin)) -- "SSH tunnel → 127.0.0.1:8080" --> UI[admin-ui<br/>nginx + React]
  Script((Import script)) -- "SSH tunnel → /api/admin/questions/import" --> UI
  UI -- "/api/* proxy" --> BE[backend<br/>Spring Boot]
  BE --> QDB[(Postgres<br/>schema: quiz)]
  Bot[bot<br/>Spring Boot] -- "HTTP /internal/*" --> BE
  Bot --> BDB[(Postgres<br/>schema: bot)]
  Bot <-- "long polling (HTTPS)" --> TG[Telegram Bot API]
```

| Component | Language | Responsibility | Communicates with |
|-----------|----------|---------------|-------------------|
| backend | Java 25, Spring Boot 4 | Topics/questions CRUD, validation, bulk import, random question selection | Postgres (`quiz` schema); called by admin-ui and bot |
| admin-ui | TypeScript, React (Vite), nginx | Admin web UI: topic tree, question editor with Markdown preview; reverse proxy for `/api` | backend via `/api/*` |
| bot | Java 25, Spring Boot 4, TelegramBots | Onboarding dialog, settings, topic selection, daily scheduler, answer handling | Telegram API, backend `/internal/*`, Postgres (`bot` schema) |
| postgres | PostgreSQL 17 | Persistence; one database, one schema per owning service | backend, bot |

## Data Model

```mermaid
erDiagram
  TOPIC ||--o{ TOPIC : "parent of"
  TOPIC ||--o{ QUESTION : contains
  QUESTION ||--|{ ANSWER_OPTION : has
  SUBSCRIBER ||--o{ SUBSCRIBER_TOPIC : selects
  SUBSCRIBER ||--o{ ANSWER : gives

  TOPIC {
    bigint id PK
    bigint parent_id FK "nullable = root"
    varchar name "unique per parent (NULLS NOT DISTINCT)"
    timestamptz created_at
  }
  QUESTION {
    bigint id PK
    bigint topic_id FK
    text text "Markdown"
    text explanation "Markdown"
    bigint version "JPA @Version, +1 on every edit"
    timestamptz created_at
    timestamptz updated_at
  }
  ANSWER_OPTION {
    bigint id PK
    bigint question_id FK "on delete cascade"
    text text
    boolean correct
    smallint position
  }
  SUBSCRIBER {
    bigint chat_id PK
    varchar username
    varchar time_zone "IANA id, nullable during onboarding"
    time send_time "local time, nullable during onboarding"
    timestamptz next_send_at "UTC, nullable when inactive"
    varchar dialog_state "AWAIT_TIME_ZONE | AWAIT_TIME | AWAIT_TOPICS | IDLE"
    boolean active "true once onboarding is finished"
    timestamptz created_at
  }
  SUBSCRIBER_TOPIC {
    bigint chat_id FK
    bigint topic_id "backend topic id, no cross-schema FK"
  }
  ANSWER {
    bigint id PK
    bigint chat_id FK "on delete cascade"
    int message_id "unique with chat_id: first tap only"
    bigint question_id "backend question id, no cross-schema FK"
    varchar question_text "plain snippet, max 200"
    boolean correct
    timestamptz answered_at
  }
```

`TOPIC`, `QUESTION`, `ANSWER_OPTION` live in schema `quiz` (owned by backend).
`SUBSCRIBER`, `SUBSCRIBER_TOPIC`, `ANSWER` live in schema `bot` (owned by bot). The bot never touches `quiz`
tables; it references topics by ID only. Unknown/deleted topic IDs are ignored by the backend.

Invariants (enforced in the backend service layer):
- A question has 3–4 options, exactly one with `correct = true`.
- Text, explanation and option text are non-blank.
- A topic cannot be moved under itself or its descendant.
- A topic can be deleted only if it has no child topics and no questions (otherwise `409`).
- Topic names are trimmed, non-blank, must not contain `/` (the import path separator), and are
  matched exactly (case-sensitive).
- `question.version` (JPA `@Version`) is incremented on every edit, including option changes, and
  exposed as the question `version`.

Subscriber lifecycle (bot):
- `/start` creates the subscriber (`active = false`) and starts onboarding (an unfinished
  onboarding restarts; an active subscriber is pointed to `/settings`, `/topics`, `/stop`):
  `AWAIT_TIME_ZONE → AWAIT_TIME → AWAIT_TOPICS → IDLE`. Finishing the topic step with at least one
  topic sets `active = true` and computes `next_send_at`.
- `/settings` (only when `active`) lets the user change time zone or time; because `active` is
  true, each step returns to `IDLE` and recomputes `next_send_at` instead of continuing onboarding.
- `/topics` reopens topic selection; "Done" requires at least one selected topic. The top level of
  the picker has an "All topics" toggle that selects every root topic (or clears the selection).
- `/settings` also offers "Topics" (opens the picker) and "All topics" (selects every root topic at
  once). "All topics" stores the root topics that exist at that moment; questions added under them
  later are included, new root topics are not.
- `/stop`, or Telegram reporting that the user blocked the bot, deletes the subscriber, its
  topics and its answer history. `/start` sets everything up again.
- Answers (ADR-0007): the first tap on each question message is stored in `answer`; `/stats`
  shows all-time, this/last calendar week (Monday start) and this/last calendar month in the
  subscriber's time zone, plus the 10 most recent answers.

### Storage Decisions
| Store | Technology | Rationale |
|-------|-----------|-----------|
| Questions & topics | PostgreSQL 17, schema `quiz`, Flyway (backend) | Relational data with tree; recursive CTE for subtree queries; `NULLS NOT DISTINCT` for root-name uniqueness |
| Subscribers | PostgreSQL 17, schema `bot`, Flyway (bot) | Same instance keeps ops simple; separate schema + migrations keep ownership clean |

## API Contracts

Errors use RFC 9457 Problem Details (`application/problem+json`). Validation errors return `400`
with a field-error list; missing entities `404`; conflicts `409`.

All admin API requests must carry the header `X-Requested-With: XMLHttpRequest`, and requests with
a body must use `Content-Type: application/json`; otherwise `403`/`415`. See Security (CSRF).

### Service: backend — admin API (via admin-ui proxy)
| Method | Path | Request | Response | Auth |
|--------|------|---------|----------|------|
| GET | `/api/admin/topics` | — | `TopicNode[]` tree (`id, name, questionCount, children[]`); `questionCount` includes descendants | Basic |
| POST | `/api/admin/topics` | `{name, parentId?}` | `201 Topic` | Basic |
| PUT | `/api/admin/topics/{id}` | `{name, parentId?}` | `Topic` | Basic |
| DELETE | `/api/admin/topics/{id}` | — | `204` / `409` if not empty | Basic |
| GET | `/api/admin/questions` | `?topicId&includeDescendants&q&page&size` | `Page<QuestionSummary>` | Basic |
| GET | `/api/admin/questions/{id}` | — | `Question` | Basic |
| POST | `/api/admin/questions` | `{topicId, text, explanation, options:[{text, correct}]}` | `201 Question` | Basic |
| PUT | `/api/admin/questions/{id}` | same as POST (options replaced; `version` changes) | `Question` | Basic |
| DELETE | `/api/admin/questions/{id}` | — | `204` | Basic |
| POST | `/api/admin/questions/import` | `[{topicPath:"Java/Concurrency", text, explanation, options:[{text, correct}]}]` | `{created, skipped, errors:[{index, message}]}` | Basic |

Import semantics: each item is validated and saved independently (partial success); missing topics
along `topicPath` (separator `/`, segments trimmed, exact case-sensitive match) are created. An item
whose `text` (trimmed) already exists in the same topic is skipped and counted in `skipped`, so
re-running an import is safe. Request body limit: 20 MB (nginx `client_max_body_size`); larger
imports must be sent in batches.

### Service: backend — internal API (Docker network only, not proxied by nginx)
| Method | Path | Request | Response | Auth |
|--------|------|---------|----------|------|
| GET | `/internal/topics` | — | `TopicNode[]` tree (`id, name, children[], questionCount`) | none (network isolation) |
| GET | `/internal/questions/random` | `?topicIds=1,2,3` (subtrees included) | `Question` (`id, version, text, explanation, options:[{position, text, correct}]`); `404` if none | none |
| GET | `/internal/questions/{id}` | — | `Question`; `404` if deleted | none |
| GET | `/actuator/health` | — | health | none |

### Service: bot — debug API (Docker network only, disabled by default)

Enabled only when `QUIZ_DEBUG_API_ENABLED=true` (the local `docker-compose.override.yml` sets it); returns `404` otherwise. The bot publishes no port, so it is called from inside a container.

| Method | Path | Request | Response | Auth |
|--------|------|---------|----------|------|
| POST | `/internal/debug/send?chatId=` | `chatId` optional; omitted → every active subscriber | `[{chatId, result}]`; `result` is `SENT`, `NO_QUESTIONS`, `NOT_SUBSCRIBED`, `CHAT_GONE`, `REJECTED`, `RETRY_LATER`, `BACKEND_UNAVAILABLE`, `RATE_LIMITED` or `FAILED` | none (network isolation) |

Sends a random question from the subscriber's topics immediately; `next_send_at` is not changed.

### Service: bot — Telegram interface
| Command / action | Behavior |
|------------------|----------|
| `/start` | Create subscriber (or restart onboarding), run onboarding: time zone → time → topics |
| `/settings` | Change time zone or daily time (see Subscriber lifecycle) |
| `/topics` | Re-open topic selection |
| `/stats` (also `/settings` → "📊 Stats") | Correct / answered and % for all time, this and last week, this and last month; 10 most recent answers |
| `/stop` | Delete subscriber, its topic selection and answer history |
| Time zone step | Inline buttons with common zones + free-text IANA id (validated with `ZoneId.of`) |
| Time step | Free text `HH:mm` |
| Topic step | Inline keyboard to navigate the tree and toggle nodes (✓); selecting a node includes descendants; "Done" button (requires ≥ 1 topic) |
| Daily question | Message body: question text + shuffled options labeled A–D (full text); inline buttons `A`–`D` |
| Answer button | Callback data `a:{questionId}:{version}:{order}:{chosen}` — `order` lists option positions in display order (e.g. `2013`), `chosen` is the pressed display index; bot fetches the question; if `404` → "This question was removed"; if `version` differs → "This question was changed". Otherwise marks chosen/correct option and adds the explanation by editing the message if the result fits in 4096 characters, else sends the explanation as a follow-up message. The answer is recorded for `/stats`, and a "➡️ Next question" button is put on the last message |
| Next question button | Callback data `next`; removes the button from that message, then sends a new random question from the subscriber's topics as a new message (schedule unchanged). A second tap is ignored; on failure the button is restored |

## Communication Patterns
- **admin-ui → backend**: synchronous HTTP via nginx reverse proxy (`/api/*`). Browser handles
  Basic auth.
- **bot → backend**: synchronous HTTP (Spring `RestClient`) on the Compose network, with short
  timeouts (connect 2 s, read 5 s). No async messaging: volume is tiny and the bot is the only
  consumer.
- **bot ↔ Telegram**: long polling (outbound HTTPS only). See [ADR-0004](adr/0004-telegram-library.md).
- **Scheduling**: bot runs a job every minute selecting `active AND next_send_at <= now()`, sends a
  question, then recomputes `next_send_at` from `time_zone` + `send_time`. See
  [ADR-0003](adr/0003-daily-scheduling.md).

## Failure Modes
| Failure | Impact | Mitigation |
|---------|--------|------------|
| Backend down/slow when bot sends daily questions | Questions not delivered | First backend error aborts the whole tick (no per-user timeout chain); `next_send_at` not advanced → retried next minute; logged |
| Backend down when user taps an answer | No explanation shown | Bot answers the callback with "Try again in a moment" |
| Backend down during topic selection | Topic tree not shown | Bot replies "Try again in a moment"; dialog state unchanged |
| Question deleted before user answers | Cannot show explanation | Bot replies "This question was removed" |
| Question edited after it was sent | Button position may map to a different option | `version` in callback data differs → bot replies "This question was changed" |
| No questions in selected topics | Nothing to send | Bot tells user and suggests `/topics`; `next_send_at` advanced to next day |
| User blocked the bot / chat not found (Telegram 403, 400 "chat not found") | Send fails permanently | Subscriber deleted |
| Other Telegram errors (5xx, network, 429) | Send fails temporarily | Each subscriber processed in its own try/catch; `next_send_at` not advanced → retried next minute; 429 respects `retry_after` |
| Telegram rejects the message (400, e.g. bad entities) | Retrying would fail forever | Logged at ERROR with the question id; `next_send_at` advanced to the next day |
| Settings edited while a question is being sent | Scheduler would overwrite the new schedule | `next_send_at` advanced with a conditional update (only if unchanged); `subscriber` uses dynamic updates so neither thread writes columns it did not change |
| Send succeeds but `next_send_at` update fails | User may receive a duplicate question | Accepted at this scale; logged |
| Bot restart / droplet reboot | Missed sends during downtime | `next_send_at <= now()` picks up overdue sends on startup; containers `restart: unless-stopped` |
| DST transition | Wrong send time | `next_send_at` computed with `ZonedDateTime` in user's zone each time |
| Postgres data loss / droplet loss | All data lost | Named Docker volume; DigitalOcean droplet backups enabled; documented `pg_dump` export command |
| Out of memory on the droplet | Containers killed / builds fail | Droplet ≥ 2 GB RAM (+ swap); JVM `-XX:MaxRAMPercentage=75` with compose `mem_limit` per container |
| Backend redeployed / starts after nginx | admin-ui returns 502 or fails to start | admin-ui `depends_on` healthy backend; nginx uses `resolver 127.0.0.11` with a variable in `proxy_pass` so the backend is re-resolved |
| Two bot instances polling with one token (e.g. local dev) | `409 Conflict`, duplicate sends | Separate bot token for local development |

## Security
- **Authentication**: admin API uses HTTP Basic (Spring Security), single user with credentials
  from env vars (`ADMIN_USERNAME`, `ADMIN_PASSWORD`). Bot users are identified by Telegram chat ID.
- **Authorization**: `/api/admin/**` requires the admin; `/internal/**` and `/actuator/health` are
  unauthenticated but only reachable on the Compose network (backend and Postgres publish no ports;
  nginx does not proxy `/internal`).
- **CSRF**: Spring Security CSRF tokens are disabled for `/api/admin/**`. Instead the backend
  requires `X-Requested-With: XMLHttpRequest` on every admin request and `application/json` bodies.
  Both force a CORS preflight, which a cross-site page cannot pass (no CORS is configured), so a
  malicious site cannot reuse the browser's cached Basic credentials. See [ADR-0006](adr/0006-admin-access.md).
- **Database access**: two DB roles created by a Postgres init script — `quiz_app` (backend) with
  privileges only on schema `quiz`, `bot_app` (bot) only on schema `bot`.
- **Secrets management**: `.env` file on the server (git-ignored), `.env.example` committed.
  Secrets: admin credentials, DB passwords, Telegram bot token. Local development uses a separate
  bot token.
- **Data encryption**: in transit — SSH tunnel for admin access, HTTPS for Telegram. At rest —
  not encrypted (no sensitive data). Optional HTTPS reverse proxy later. See
  [ADR-0006](adr/0006-admin-access.md).

## Deployment
- **Infrastructure**: one DigitalOcean droplet (≥ 2 GB RAM, plus a swap file) with Docker +
  Docker Compose and droplet backups enabled. Services: `postgres`, `backend`, `bot`, `admin-ui`.
  Only `admin-ui` publishes a port: `127.0.0.1:8080:80`. All services `restart: unless-stopped`,
  with healthchecks; `backend` and `bot` wait for healthy `postgres`; `admin-ui` waits for healthy
  `backend`.
- **Resources**: JVMs run with `-XX:MaxRAMPercentage=75`; compose `mem_limit` ≈ 384 MB per Java
  service, 256 MB Postgres, 64 MB nginx.
- **nginx**: `client_max_body_size 20m`; `resolver 127.0.0.11` + variable `proxy_pass` for `/api/`;
  SPA fallback to `index.html`.
- **Healthchecks**: use tools present in the runtime image (e.g. `wget` from a busybox-based layer,
  or a JDK-based check); `pg_isready` for Postgres.
- **Build**: multi-stage Dockerfiles (Maven + JDK build → JRE runtime; Node build → nginx).
- **CI/CD**: none initially; deploy = `git pull && docker compose up -d --build` on the droplet.
- **Backups**: DigitalOcean droplet backups; manual export with
  `docker compose exec postgres pg_dump -U postgres quizer > backup.sql`.
- **Observability**: structured logs to stdout (`docker compose logs`), Spring Actuator health
  endpoints used by Compose healthchecks.

## Key ADRs
- [ADR-0001](adr/0001-service-decomposition.md) — Backend owns question data; bot is an API client with its own schema
- [ADR-0002](adr/0002-tech-stack.md) — Java 25 + Spring Boot 4 + Maven, PostgreSQL 17, React + Vite, Docker Compose monorepo
- [ADR-0003](adr/0003-daily-scheduling.md) — Per-subscriber `next_send_at` in UTC, polled every minute
- [ADR-0004](adr/0004-telegram-library.md) — TelegramBots core modules with long polling, no Spring starter
- [ADR-0005](adr/0005-markdown-rendering.md) — Store Markdown; render to Telegram HTML in the bot
- [ADR-0006](adr/0006-admin-access.md) — Admin access via SSH tunnel + HTTP Basic; HTTPS deferred
- [ADR-0007](adr/0007-answer-statistics.md) — Store answers in the bot schema for `/stats`; first tap per message counts
