package com.quizer.bot.telegram;

import java.util.List;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.ParseMode;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

public class TelegramBotMessenger implements BotMessenger {

  private final TelegramClient client;

  public TelegramBotMessenger(TelegramClient client) {
    this.client = client;
  }

  @Override
  public void send(long chatId, OutgoingMessage message) {
    SendMessage method = new SendMessage(String.valueOf(chatId), message.text());
    if (message.html()) {
      method.setParseMode(ParseMode.HTML);
    }
    if (!message.keyboard().isEmpty()) {
      method.setReplyMarkup(markup(message.keyboard()));
    }
    execute(() -> client.execute(method), "send to chat " + chatId);
  }

  @Override
  public void edit(long chatId, int messageId, OutgoingMessage message) {
    EditMessageText method =
        EditMessageText.builder()
            .chatId(String.valueOf(chatId))
            .messageId(messageId)
            .text(message.text())
            .build();
    if (message.html()) {
      method.setParseMode(ParseMode.HTML);
    }
    if (!message.keyboard().isEmpty()) {
      method.setReplyMarkup(markup(message.keyboard()));
    }
    execute(() -> client.execute(method), "edit message in chat " + chatId);
  }

  @Override
  public void answerCallback(String callbackId, String text) {
    AnswerCallbackQuery method = new AnswerCallbackQuery(callbackId);
    if (text != null) {
      method.setText(text);
    }
    execute(() -> client.execute(method), "answer callback");
  }

  @Override
  public void editKeyboard(long chatId, int messageId, List<List<Button>> keyboard) {
    EditMessageReplyMarkup method =
        EditMessageReplyMarkup.builder()
            .chatId(String.valueOf(chatId))
            .messageId(messageId)
            .build();
    if (!keyboard.isEmpty()) {
      method.setReplyMarkup(markup(keyboard));
    }
    execute(() -> client.execute(method), "edit keyboard in chat " + chatId);
  }

  private static InlineKeyboardMarkup markup(List<List<Button>> rows) {
    return new InlineKeyboardMarkup(
        rows.stream()
            .map(row ->
                new InlineKeyboardRow(
                    row.stream()
                        .map(b ->
                            InlineKeyboardButton.builder()
                                .text(b.text())
                                .callbackData(b.callbackData())
                                .build())
                        .toList()))
            .toList());
  }

  private interface TelegramCall {
    void run() throws TelegramApiException;
  }

  private static void execute(TelegramCall call, String action) {
    try {
      call.run();
    } catch (TelegramApiRequestException e) {
      Integer retryAfter = e.getParameters() == null ? null : e.getParameters().getRetryAfter();
      throw new TelegramSendException(
          "Telegram rejected " + action + ": " + e.getApiResponse(),
          e.getErrorCode(),
          retryAfter,
          e);
    } catch (TelegramApiException e) {
      throw new TelegramSendException("Failed to " + action, null, null, e);
    }
  }
}
