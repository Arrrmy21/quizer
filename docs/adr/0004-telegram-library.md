# ADR-0004: Telegram integration via TelegramBots core modules with long polling

**Status**: Accepted
**Date**: 2026-12-22

## Context
The bot needs to receive messages and callback queries and send messages with inline keyboards.
The droplet exposes no public HTTP ports.

## Options Considered
### Option A: TelegramBots (rubenlagus) `telegrambots-longpolling` + `telegrambots-client`, wired manually as Spring beans
- Pros: most widely used Java Telegram library, actively maintained; long polling needs no
  inbound port or TLS; no dependency on the Spring starter's Spring Boot version.
- Cons: a little manual wiring.

### Option B: TelegramBots Spring Boot starter
- Pros: auto-configuration.
- Cons: may lag behind Spring Boot 4 compatibility.

### Option C: Webhooks
- Pros: lower latency.
- Cons: require a public HTTPS endpoint — contradicts the no-public-port setup.

## Decision
Option A with long polling. The exact library version is verified against Spring Boot 4 / Java 25
when the bot project is created.

## Consequences
- Update handling is a plain consumer bean dispatching to command/callback handlers.
- The Telegram client is behind a small interface so handlers can be unit-tested without Telegram.
