package com.quizer.bot.telegram;

/**
 * An inline keyboard button.
 *
 * @param callbackData at most 64 bytes (Telegram limit)
 */
public record Button(String text, String callbackData) {}
