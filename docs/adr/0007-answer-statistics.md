# ADR-0007: Store answers in the bot schema for user statistics

**Status**: Accepted
**Date**: 2026-12-23

## Context
The original requirements excluded scores and answer history. The user now wants every subscriber
to see their own results: the share of correct answers for all time, this and last week, this and
last month, plus their recent answers. A "Next question" button lets users answer more than one
question a day, so the history is no longer one row per day.

## Options Considered
### Option A: `answer` table in the `bot` schema, one row per answered message
- Pros: the bot already owns subscriber data; no backend or API change; periods are simple range
  counts; a unique `(chat_id, message_id)` makes repeated taps harmless.
- Cons: a short copy of the question text is duplicated in the bot schema for history display.

### Option B: Store answers in the backend (`quiz` schema) through a new internal endpoint
- Pros: statistics per topic or level would be easy (the backend knows the topic tree).
- Cons: the backend would hold user data, breaking ADR-0001 (backend never stores bot users);
  a new write API on the internal network.

### Option C: Aggregate counters per subscriber (no history rows)
- Pros: tiny storage.
- Cons: cannot answer "last week" or "last month" retroactively, no recent-answers list.

## Decision
Option A. Table `bot.answer (chat_id FK → subscriber ON DELETE CASCADE, message_id, question_id,
question_text, correct, answered_at)` with `UNIQUE (chat_id, message_id)`; rows are inserted with
`ON CONFLICT DO NOTHING`, so only the first tap on a question message counts. Periods are calendar
weeks (Monday start) and months in the subscriber's time zone. Answers are deleted with the
subscriber (`/stop`, blocked bot).

## Consequences
- `/stats` needs only bot-schema queries; the backend is unchanged.
- Statistics per topic or level are not possible yet: the bot does not know a question's topic.
  Adding it later means extending the internal question DTO with a topic id or path.
- `question_text` is a plain snippet (max 80 characters shown), so history stays readable after
  the question is edited or deleted in the backend.
