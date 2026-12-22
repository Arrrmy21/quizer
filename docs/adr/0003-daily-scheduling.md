# ADR-0003: Daily scheduling via per-subscriber next_send_at

**Status**: Accepted
**Date**: 2026-12-22

## Context
Each subscriber chooses a time zone and a local time for one daily question. Delivery must survive
restarts and handle DST correctly. There is a single bot instance.

## Options Considered
### Option A: Store `next_send_at` (UTC) per subscriber; poll every minute
- Pros: simple query; survives restarts (overdue rows are picked up); DST handled when computing
  the next instant with `ZonedDateTime`; easy to test with an injected `Clock`.
- Cons: up to ~1 minute latency; a DB query every minute (trivial at this scale).

### Option B: One in-memory scheduled task per subscriber
- Pros: exact timing.
- Cons: must rebuild all tasks on startup; complex to keep in sync with settings changes.

### Option C: Quartz scheduler
- Pros: persistent jobs.
- Cons: heavy dependency and extra tables for a trivial need.

## Decision
Option A. A `@Scheduled(fixedDelay = 60s)` job selects `active AND next_send_at <= now()`, sends a
question, and on success sets `next_send_at` to the next occurrence of `send_time` in `time_zone`
strictly after now. Single instance — no distributed locking needed.

Error handling per tick:
- Each subscriber is processed in its own try/catch so one failure does not affect others.
- The first backend error (down, timeout) aborts the whole tick; unprocessed subscribers keep their
  `next_send_at` and are retried next minute. This avoids chaining one timeout per subscriber.
- "No questions in selected topics" → user is told, `next_send_at` is advanced (no retry storm).
- Telegram 403 (blocked) or 400 "chat not found" → permanent: the subscriber is deleted.
- Other Telegram errors (5xx, network, 429) → temporary: `next_send_at` unchanged; 429 respects
  `retry_after`.
- If the send succeeds but updating `next_send_at` fails, the user may get a duplicate. Accepted at
  this scale and logged.

## Consequences
- `next_send_at` is recomputed whenever time zone or time changes.
- If the bot is ever scaled to multiple instances, row locking (`FOR UPDATE SKIP LOCKED`) is needed.
