package org.mizgir.telegram.auto.bot.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Данные клавиатуры.
 *
 * @param replyKeyboardType Тип данных.
 * @param data Дополнительные данные.
 * @author Ирина Мизгир
 * @date 04.10.2026 19:12
 */
public record ReplyKeyboardData(ReplyKeyboardType replyKeyboardType, String data) {

  /**
   * Тип данных.
   */
  @RequiredArgsConstructor
  public enum ReplyKeyboardType {

    /**
     * Введенный пробег.
     */
    ENTERED_RUN("Текущий пробег");

    /**
     * Сообщение.
     */
    @Getter
    private final String message;
  }
}
