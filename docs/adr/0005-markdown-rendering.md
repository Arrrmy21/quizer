# ADR-0005: Store Markdown; render to Telegram HTML in the bot

**Status**: Accepted
**Date**: 2026-12-22

## Context
Questions and explanations need formatting, especially code blocks. Telegram supports a limited
HTML subset and MarkdownV2, which requires escaping many characters and fails the whole message on
a single mistake.

## Options Considered
### Option A: Store CommonMark Markdown; bot converts to Telegram-supported HTML
- Pros: admin writes normal Markdown (and the import script produces it); robust escaping via HTML
  entities; admin UI can preview the same Markdown.
- Cons: conversion code in the bot; unsupported elements (headings, lists, tables) must be degraded
  to plain text/bold.

### Option B: Store Telegram MarkdownV2 directly
- Pros: no conversion.
- Cons: fragile escaping; not standard Markdown; poor preview in the admin UI.

## Decision
Option A. The bot parses Markdown with `commonmark-java` and renders only Telegram-supported tags
(`b`, `i`, `code`, `pre`, `a`, ...), escaping everything else. Answer option text is plain text,
shown in full in the message body labeled A–D, with short `A`–`D` inline buttons (Telegram
truncates long button labels). The admin UI previews with a React Markdown renderer.

## Consequences
- New dependencies: `commonmark` (bot) and a Markdown renderer in the UI — approved as part of this ADR.
- Messages must stay under Telegram limits (4096 chars text). After an answer, the bot edits the
  question message to add the result and explanation if it fits; otherwise it sends the explanation
  as a follow-up message.
