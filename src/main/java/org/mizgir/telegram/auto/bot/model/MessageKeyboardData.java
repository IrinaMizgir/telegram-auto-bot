package org.mizgir.telegram.auto.bot.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * Данные клавиатуры.
 *
 * @param type Тип данных.
 * @param data Дополнительные данные.
 * @author Ирина Мизгир
 * @date 04.10.2026 19:12
 */
public record MessageKeyboardData(MessageKeyboardType type, @Nullable KeyboardData data) {

  /**
   * Тип данных.
   */
  @RequiredArgsConstructor
  public enum MessageKeyboardType {

    /**
     * Регистрация.
     */
    REGISTER("🚗 Создать профиль автомобиля"),

    /**
     * Информация за период.
     */
    INFO_BY_PERIOD("Период"),

    /**
     * Информация за год.
     */
    INFO_BY_YEAR("Год"),

    /**
     * Информация за месяц.
     */
    INFO_BY_MONTH("Месяц"),

    /**
     * Информация за день.
     */
    INFO_BY_DAY("День"),

    /**
     * Уведомление для CO.
     */
    M_NOTIFICATION("Добавить уведомления");

    /**
     * Сообщение.
     */
    @Getter
    private final String message;
  }

}
