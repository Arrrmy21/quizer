package com.quizer.bot.telegram;

/** A pressed inline button. */
public record IncomingCallback(
    long chatId, int messageId, String callbackId, String data, String username) {}
