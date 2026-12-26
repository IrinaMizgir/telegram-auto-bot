package org.mizgir.telegram.auto.bot.service;

import lombok.RequiredArgsConstructor;
import org.mizgir.telegram.auto.bot.entity.MaintenanceNotificationEntity;
import org.mizgir.telegram.auto.bot.model.TelegramSimpleMessage;
import org.mizgir.telegram.auto.bot.tg.TelegramAutoBot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Сервис для отправки уведомлений в телеграм.
 *
 * @author Ирина Мизгир
 * @date 26.12.2026 16:24
 */
@Service
@RequiredArgsConstructor
public class TelegramSendNotificationService {

  private final MaintenanceNotificationService maintenanceNotificationService;

  private final TelegramAutoBot telegramAutoBot;

  /**
   * Отправит уведомление в телеграм чат.
   *
   * @param autoEntityId Идентификатор автомобиля.
   * @param run Пробег.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void sendNotification(Integer autoEntityId, Long run) {
    maintenanceNotificationService.findAllToNotify(autoEntityId, run)
        .forEach(this::sendNotification);
  }

  /**
   * Отправит уведомления.
   *
   * @param maintenanceNotification Уведомление.
   */
  private void sendNotification(MaintenanceNotificationEntity maintenanceNotification) {
    Long chatId = maintenanceNotification.getAuto().getUser().getChatId();
    String message = maintenanceNotification.getMessage();
    telegramAutoBot.sendSimpleMessage(new TelegramSimpleMessage(chatId, message));
    maintenanceNotificationService.saveAfterSendNotification(maintenanceNotification);


  }
}
