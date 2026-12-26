package org.mizgir.telegram.auto.bot.model;

import java.util.Collections;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.mizgir.telegram.auto.bot.model.MessageKeyboardData.MessageKeyboardType;

/**
 * Введенная информация.
 *
 * @param result Результат.
 * @param message Сообщение.
 * @param types Типы кнопок.
 * @param keyboardData Данные клавиатуры.
 * @author Ирина Мизгир
 * @date 12.10.2026 21:59
 */
public record EnterResult(
    boolean result,
    String message,
    Set<MessageKeyboardType> types,
    @Nullable KeyboardData keyboardData
) {

  public EnterResult(boolean result, String message) {
    this(result, message, Collections.emptySet(), null);
  }

  public EnterResult(boolean result, String message, Set<MessageKeyboardType> types) {
    this(result, message, types, null);
  }

}
