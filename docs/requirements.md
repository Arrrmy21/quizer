# Requirements

## Overview
Quizer is a personal interview-preparation system. An admin maintains a bank of multiple-choice
questions (general programming, design patterns, language-specific topics) organized in a topic
tree of arbitrary depth. A Telegram bot sends each subscribed user one random question per day at
the time they choose, from the topic branches they selected. After the user answers, the bot
reveals the correct option and a detailed explanation. Questions will be bulk-loaded later by an
external script through a JSON import endpoint. All components run in Docker.

## Users & Personas
| Persona | Description | Key needs |
|---------|-------------|-----------|
| Admin | The single owner of the system | Create/edit/delete topics and questions via a web UI; bulk import questions as JSON |
| Bot user | Any Telegram user | Subscribe, choose topics, set daily time and time zone, receive and answer one question per day |

## Core Flows
### Flow: Admin manages questions
1. Admin opens an SSH tunnel to the server and opens the admin panel (React) in a browser.
2. Admin authenticates (HTTP Basic, credentials from environment variables).
3. Admin creates/edits topics in a tree of any depth.
4. Admin creates a question: text, topic, exactly 1 correct and 2–3 wrong options, explanation.
   Question text and explanation support Markdown, including code blocks.
5. Validation errors (e.g. wrong number of options, missing correct option) are shown in the UI.

### Flow: Bulk import
1. A script sends `POST` with a JSON array of questions (topic referenced by path, e.g. `Java/Concurrency`).
2. The backend validates all items; missing topics in the path are created.
3. Items whose text already exists in the same topic are skipped, so re-running the script is safe.
4. Response reports created and skipped counts and per-item errors.

### Flow: Bot onboarding
1. User sends `/start`.
2. Bot asks for the time zone (from a list of common zones or typed IANA name).
3. Bot asks for the daily time (e.g. `09:00`).
4. Bot shows the topic tree; user selects one or more branches (selecting a node includes all descendants).
5. Bot confirms the subscription. Settings can be changed later (`/settings`, `/topics`, `/stop`).

### Flow: Daily question
1. At the user's local time, the bot picks a random question from the user's selected branches.
   Repeats are allowed (pure random).
2. Bot sends the question with 3–4 shuffled options listed as A/B/C/D in the message body and
   short A–D answer buttons.
3. User taps an answer; the bot marks it right/wrong and shows the correct answer and explanation.
4. Error cases: no questions in selected topics → bot tells the user and suggests changing topics;
   user blocked the bot → subscriber is deleted; question changed or removed since it was sent →
   bot says so.

## Non-Functional Requirements
- **Load**: small — up to hundreds of bot users, thousands of questions; one message per user per day.
- **Latency**: no strict targets; bot replies within a few seconds; daily delivery within ~1 minute of the chosen time.
- **Availability**: best effort, single server; services restart automatically after crash/reboot.
- **Data retention**: questions kept indefinitely; bot user settings are deleted when the user sends
  `/stop` or blocks the bot, together with their answer history (used for `/stats`).
- **Backups**: DigitalOcean droplet backups enabled; manual `pg_dump` export documented.
- **Compliance**: none specific. Only Telegram chat ID, username and settings are stored.

## Integrations
| System | Direction | Protocol | Purpose |
|--------|-----------|----------|---------|
| Telegram Bot API | Outbound | HTTPS, long polling | Receive user messages/button presses, send questions |
| Import script | Inbound | HTTP JSON | Bulk load questions (via SSH tunnel) |

## Constraints
- **Budget**: single small VPS (DigitalOcean droplet, at least 2 GB RAM).
- **Team**: one developer (the admin) plus AI agent.
- **Timeline**: no deadline.
- **Deployment**: Docker Compose on one DigitalOcean droplet. Admin UI/API bound to localhost and
  reached via SSH tunnel; no public HTTP ports. HTTPS via reverse proxy is an optional later task.
- **Stack**: Java (backend and bot), React (admin panel).

## Non-Goals
- Streaks, leaderboards, spaced repetition. (Per-user statistics and answer history were added
  later, see ADR-0007.)
- Multiple admins, roles, or admin user management.
- A user-facing web app (users interact only through Telegram).
- Question types other than single-choice (1 correct + 2–3 wrong).
- Schedules other than once per day.
- Localization (bot and admin UI are English only).

## Open Questions
- [ ] Domain and HTTPS for the admin panel — deferred; optional task in the plan.
