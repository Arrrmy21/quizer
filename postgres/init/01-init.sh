#!/bin/sh
# Runs once, on first start with an empty data volume.
# Each service gets its own role that owns (and can only use) its own schema.
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v quiz_password="$QUIZ_DB_PASSWORD" \
  -v bot_password="$BOT_DB_PASSWORD" <<'SQL'
CREATE ROLE quiz_app LOGIN PASSWORD :'quiz_password';
CREATE ROLE bot_app LOGIN PASSWORD :'bot_password';

CREATE SCHEMA quiz AUTHORIZATION quiz_app;
CREATE SCHEMA bot AUTHORIZATION bot_app;

REVOKE ALL ON SCHEMA public FROM PUBLIC;
SQL
