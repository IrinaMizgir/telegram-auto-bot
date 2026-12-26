package org.mizgir.telegram.auto.bot.model;

import java.util.Set;
import org.mizgir.telegram.auto.bot.model.MessageKeyboardData.MessageKeyboardType;

/**
 * Информация текущих данных.
 *
 * @param types Типы кнопок для сообщений.
 * @param message Сообщение.
 * @author Ирина Мизгир
 * @date 12.10.2026 21:59
 */
public record CreateDataResult(Set<MessageKeyboardType> types, String message) {

}
