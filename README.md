# Quizer

Interview-prep quiz system:

- **backend** (Java 25, Spring Boot 4): stores topics and questions; admin API and internal API.
- **admin-ui** (React + nginx): web UI for managing topics and questions.
- **bot** (Java 25, Spring Boot 4): Telegram bot that sends each subscriber one random question a
  day at their chosen time, from the topics they picked, and reveals the explanation after they
  answer.
- **postgres** (PostgreSQL 17).

Design docs: [requirements](docs/requirements.md), [architecture](docs/architecture.md),
[ADRs](docs/adr/), [plan](docs/plan.md).

## Run locally

Requirements: Docker with Compose.

```bash
cp .env.example .env    # then edit the passwords and the bot token
docker compose up -d --build
```

- Admin UI: <http://localhost:8080>. The browser asks for `ADMIN_USERNAME` / `ADMIN_PASSWORD`.
- To run without Telegram, set `TELEGRAM_POLLING_ENABLED=false` (the token may then stay empty).
- Logs: `docker compose logs -f backend` (or `bot`, `admin-ui`, `postgres`).

Use a **separate bot** (its own token from @BotFather) for local development. Two instances
polling with the same token conflict and can send duplicate questions.

### Development

| Part | Requirements | Commands (run inside the folder) |
|------|--------------|----------------------------------|
| `backend/`, `bot/` | JDK 25, Docker running (tests use Testcontainers) | `./mvnw verify` runs tests and the formatting check; `./mvnw spotless:apply` formats |
| `admin-ui/` | Node 24 | `npm ci`, `npm run dev`, `npm test`, `npm run lint`, `npm run build` |

`npm run dev` proxies `/api` to `http://localhost:8080` (override with `VITE_BACKEND_URL`).

### Local overrides

`docker-compose.override.yml` (git-ignored, merged automatically by Compose) holds settings
for this machine only:

- Postgres on `127.0.0.1:5432`. Connect as `postgres` / `POSTGRES_PASSWORD` to database
  `quizer`. Schema `quiz` holds topics and questions; schema `bot` holds subscribers
  (`bot.subscriber`, `bot.subscriber_topic`).
- The bot's debug API is turned on.

Never put this file on the server. Without it, Postgres is reachable only with
`docker compose exec postgres psql -U postgres quizer`.

### Send a question now (debug API)

Sends a random question right away, without changing the daily schedule. Works only with
`QUIZ_DEBUG_API_ENABLED=true`, which the local override sets.

```bash
# one subscriber (chat ids: SELECT chat_id, username FROM bot.subscriber;)
docker compose exec bot wget -qO- --post-data '' "http://localhost:8080/internal/debug/send?chatId=123456789"
# every active subscriber
docker compose exec bot wget -qO- --post-data '' http://localhost:8080/internal/debug/send
```

The response lists each chat with a result such as `SENT`, `NO_QUESTIONS` or `NOT_SUBSCRIBED`.

## Deploy to a DigitalOcean droplet

1. Create an Ubuntu droplet with **at least 2 GB RAM** and enable **droplet backups**.
2. Add a swap file. The images are built on the droplet, and the Maven and Node builds need
   headroom:
   ```bash
   sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
   sudo mkswap /swapfile && sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```
3. Install Docker Engine with the Compose plugin
   ([docs](https://docs.docker.com/engine/install/ubuntu/)).
4. Clone the repository, create `.env` from `.env.example` with strong passwords and the
   production bot token, then start everything:
   ```bash
   docker compose up -d --build
   ```
5. To deploy a new version:
   ```bash
   git pull && docker compose up -d --build
   ```

Only the admin UI publishes a port, and only on the droplet's `127.0.0.1:8080`. Nothing is
reachable from the internet; the bot uses outbound long polling.

### Open the admin UI (SSH tunnel)

```bash
ssh -L 8080:localhost:8080 user@<droplet-ip>
```

Keep the session open and browse to <http://localhost:8080>.

### Backups

- Droplet backups cover the whole machine, including the database volume.
- Manual export (copy the file off the droplet afterwards):
  ```bash
  docker compose exec -T postgres pg_dump -U postgres --clean --if-exists quizer > quizer-$(date +%F).sql
  ```
- Restore (replaces the current data):
  ```bash
  docker compose stop backend bot
  docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -q -U postgres quizer < quizer-YYYY-MM-DD.sql
  docker compose start backend bot
  ```

## Importing questions

`POST /api/admin/questions/import` takes a JSON array. Missing topics along `topicPath` are
created (segments are trimmed and matched exactly, case-sensitive). Items whose text already
exists in the same topic are skipped, so re-running an import is safe. Each item is saved on its
own, and failures are reported per item.

```json
[
  {
    "topicPath": "Java/Concurrency",
    "text": "What does `volatile` guarantee?",
    "explanation": "**Visibility** of writes across threads, not atomicity.",
    "options": [
      { "text": "Visibility", "correct": true },
      { "text": "Atomicity", "correct": false },
      { "text": "Mutual exclusion", "correct": false }
    ]
  }
]
```

A ready set of 275 Java interview questions (Ukrainian, topics split by Junior/Middle/Senior) is in
`data/java-interview.json`; import it with the command below.

Each question has 3 or 4 options, exactly one of them correct. Question text and explanation are
Markdown, code blocks included.

Send the request through the SSH tunnel, with the two headers the API requires:

```bash
curl -u "$ADMIN_USERNAME:$ADMIN_PASSWORD" \
  -H "X-Requested-With: XMLHttpRequest" \
  -H "Content-Type: application/json" \
  --data @questions.json \
  http://localhost:8080/api/admin/questions/import
```

The response looks like `{"created": 10, "skipped": 2, "errors": [{"index": 5, "message": "..."}]}`.
Requests are limited to 20 MB; split larger imports into batches.

## Bot commands

| Command | Action |
|---------|--------|
| `/start` | Subscribe: choose time zone, daily time and topics |
| `/settings` | Change time zone, time or topics; see stats |
| `/topics` | Change topics (or "🌐 All topics") |
| `/stats` | Your % of correct answers (all time, this/last week, this/last month) and recent answers |
| `/stop` | Unsubscribe and delete your settings |
