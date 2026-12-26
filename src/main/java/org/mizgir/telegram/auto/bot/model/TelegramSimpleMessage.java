package org.mizgir.telegram.auto.bot.model;

/**
 * Простое сообщение для отправки в телеграм.
 *
 * @author Ирина Мизгир
 * @date 22.12.2026 22:51
 */
public record TelegramSimpleMessage(Long chatId, String message) {

}
