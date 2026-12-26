package org.mizgir.telegram.auto.bot.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mizgir.telegram.auto.bot.entity.AutoEntity;
import org.mizgir.telegram.auto.bot.events.AutoEntityUpdateRunEvent;
import org.mizgir.telegram.auto.bot.service.TelegramSendNotificationService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Слушатель изменений автомобиля.
 *
 * @author Ирина Мизгир
 * @date 20.12.2026 16:22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoEntityTransactionEventListener {

  private final TelegramSendNotificationService telegramSendNotificationService;

  /**
   * Обработчик события обновления пробега автомобиля.
   *
   * @param event Событие обновления пробега автомобиля.
   */
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onAutoEntityUpdateRunEvent(AutoEntityUpdateRunEvent event) {
    AutoEntity autoEntity = event.autoEntity();
    log.info("AutoEntity updated");
    telegramSendNotificationService.sendNotification(autoEntity.getId(), autoEntity.getRun());
  }

}
