package org.mizgir.telegram.auto.bot.listener;

import jakarta.persistence.PostUpdate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mizgir.telegram.auto.bot.entity.AutoEntity;
import org.mizgir.telegram.auto.bot.entity.AutoEntity.RegistrationStatus;
import org.mizgir.telegram.auto.bot.events.AutoEntityUpdateRunEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Слушатель изменений автомобиля.
 *
 * @author Ирина Мизгир
 * @date 20.12.2026 16:22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoEntityJpaListener {

  private final ApplicationEventPublisher eventPublisher;

  /**
   * Обработчик после обновления.
   *
   * @param autoEntity Автомобиль.
   */
  @PostUpdate
  public void onAfterUpdate(AutoEntity autoEntity) {
    if (RegistrationStatus.FINISHED.equals(autoEntity.getStatus())) {
      eventPublisher.publishEvent(new AutoEntityUpdateRunEvent(autoEntity));
    }

  }
}
