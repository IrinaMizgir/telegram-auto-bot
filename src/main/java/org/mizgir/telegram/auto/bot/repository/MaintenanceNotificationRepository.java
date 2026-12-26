package org.mizgir.telegram.auto.bot.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.mizgir.telegram.auto.bot.entity.MaintenanceNotificationEntity;
import org.mizgir.telegram.auto.bot.entity.MaintenanceNotificationEntity.MaintenanceNotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Репозиторий для работы с уведомлениями СО.
 *
 * @author Ирина Мизгир
 * @date 17.12.2026 21:22
 */
@Repository
public interface MaintenanceNotificationRepository extends JpaRepository<MaintenanceNotificationEntity, Integer> {

  /**
   * Получит объект уведомления "СО" по идентификатору уведомления и статусу.
   *
   * @param maintenanceId Идентификатор уведомления.
   * @param status Статус.
   * @return Объект уведомления "СО".
   */
  MaintenanceNotificationEntity getByMaintenanceIdAndStatusNot(
      Integer maintenanceId,
      MaintenanceNotificationStatus status
  );

  /**
   * Найдёт объект уведомления "СО" по идентификатору уведомления и статусу.
   *
   * @param maintenanceId Идентификатор уведомления.
   * @param status Статус.
   * @return Опциональный объект уведомления "СО".
   */
  Optional<MaintenanceNotificationEntity> findByMaintenanceIdAndStatusNot(
      Integer maintenanceId,
      MaintenanceNotificationStatus status
  );

  /**
   * Получит уведомление по идентификатору авто и не соответствующи статусам.
   *
   * @param id Идентификатор автомобиля.
   * @param statuses Не соответствующие статусы.
   * @return Уведомление.
   */
  MaintenanceNotificationEntity getByAutoIdAndStatusNotIn(Integer id, Set<MaintenanceNotificationStatus> statuses);

  /**
   * Найдет список уведомлений по идентификатору автомобиля и где дистанция меньше или равна и по статусу.
   *
   * @param autoId Идентификатор автомобиля.
   * @param status Статус.
   * @param distance Дистанция.
   * @return Список уведомлений.
   */
  List<MaintenanceNotificationEntity> findAllByAutoIdAndStatusAndDistanceIsLessThanEqual(Integer autoId,
      MaintenanceNotificationStatus status, Long distance);
}
