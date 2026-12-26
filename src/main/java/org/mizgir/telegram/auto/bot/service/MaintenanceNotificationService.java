package org.mizgir.telegram.auto.bot.service;

import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.mizgir.telegram.auto.bot.entity.AutoEntity;
import org.mizgir.telegram.auto.bot.entity.MaintenanceEntity;
import org.mizgir.telegram.auto.bot.entity.MaintenanceNotificationEntity;
import org.mizgir.telegram.auto.bot.entity.MaintenanceNotificationEntity.MaintenanceNotificationStatus;
import org.mizgir.telegram.auto.bot.entity.UserActionStateEntity.ActionType;
import org.mizgir.telegram.auto.bot.factory.DataResultFactory;
import org.mizgir.telegram.auto.bot.model.CreateDataResult;
import org.mizgir.telegram.auto.bot.model.EnterResult;
import org.mizgir.telegram.auto.bot.repository.MaintenanceNotificationRepository;
import org.mizgir.telegram.auto.bot.util.NumberOps;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * @author Ирина Мизгир
 * @date 17.12.2026 15:13
 */

@Service
@RequiredArgsConstructor
public class MaintenanceNotificationService {

  private static final int DISTANCE_NOTIFICATION_OFFSET = 5;

  private final MaintenanceNotificationRepository maintenanceNotificationRepository;

  private final UserActionStateService userActionStateService;

  private final MaintenanceService maintenanceService;

  private final DataResultFactory dataResultFactory;

  private final AutoService autoService;

  /**
   * Создаст уведомление.
   *
   * @param telegramUserId Идентификатор пользователя.
   * @param maintenanceId Идентификатор СО.
   * @return Данные результата создание.
   */
  @Transactional
  public CreateDataResult create(Long telegramUserId, Integer maintenanceId) {
    userActionStateService.changeActionTypeById(telegramUserId, ActionType.ENTER_MAINTENANCE_NOTIFICATION);
    maintenanceNotificationRepository.findByMaintenanceIdAndStatusNot(
        maintenanceId,
        MaintenanceNotificationStatus.FINISHED
    ).ifPresentOrElse(
        this::onUpsertOnFindMaintenance
        , () -> create(maintenanceService.getById(maintenanceId)));
    //TODO Обработка несколько уведомлений для одного и того же CO

    return dataResultFactory.createValid("""
         \uD83D\uDD27 Уведомление.\s
        \s
         Введите через сколько напомнить автомобиля в километрах.
         Например: 608 или 120500.
        \s
         \uD83D\uDC47Напишите пробег:""");
  }

  /**
   * Обрабатывает найденную существующую запись уведомления СО.
   *
   * @param maintenanceNotificationEntity Найденная существующая запись уведомления СО.
   *
   */
  private void onUpsertOnFindMaintenance(MaintenanceNotificationEntity maintenanceNotificationEntity) {
    if (!MaintenanceNotificationStatus.ENTER_MESSAGE.equals(maintenanceNotificationEntity.getStatus())) {
      maintenanceNotificationRepository.deleteById(maintenanceNotificationEntity.getId());
      maintenanceNotificationRepository.flush();//Для того что сразу выполнился delete, так как Hibernate сортирует операции.
      create(maintenanceNotificationEntity.getMaintenance());
    }
  }

  /**
   * Создает новую запись уведомления СО.
   *
   * @param maintenance СО.
   */
  private void create(MaintenanceEntity maintenance) {
    MaintenanceNotificationEntity maintenanceNotificationEntity = new MaintenanceNotificationEntity();
    maintenanceNotificationEntity.setMaintenance(maintenance);
    maintenanceNotificationEntity.setAuto(maintenance.getAuto());
    maintenanceNotificationRepository.save(maintenanceNotificationEntity);
  }

  /**
   * Вводит данные уведомлений.
   *
   * @param telegramUserId Идентификатор телеграм пользователя.
   * @param text Сообщение.
   * @return Результат ввода.
   */
  public EnterResult enterMaintenanceNotificationData(Long telegramUserId, String text) {
    AutoEntity autoEntity = autoService.getByUserId(telegramUserId);
    MaintenanceNotificationEntity maintenanceNotificationEntity = maintenanceNotificationRepository
        .getByAutoIdAndStatusNotIn(
            autoEntity.getId(),
            Set.of(MaintenanceNotificationStatus.FINISHED, MaintenanceNotificationStatus.SENT)
        );
    MaintenanceNotificationStatus status = maintenanceNotificationEntity.getStatus();

    EnterMaintenanceNotificationInformationResultType resultType = trySetNewData(text, status,
        maintenanceNotificationEntity);
    if (resultType.success) {

      MaintenanceNotificationStatus nextStatus = MaintenanceNotificationStatus.getNextStatus(status);
      maintenanceNotificationEntity.setStatus(nextStatus);
      maintenanceNotificationRepository.save(maintenanceNotificationEntity);

      if (EnterMaintenanceNotificationInformationResultType.SUCCESS.equals(resultType)) {
        String successMessageBuilder = "Напомнить о: "
            + maintenanceNotificationEntity.getMessage()
            + "\n"
            + "когда пробег достигнет: "
            + (maintenanceNotificationEntity.getDistance() - DISTANCE_NOTIFICATION_OFFSET)
            + " км.";

        return new EnterResult(true, resultType.message + successMessageBuilder);
      }

    }
    return new EnterResult(resultType.success, resultType.message);

  }

  private EnterMaintenanceNotificationInformationResultType trySetNewData(
      String text,
      MaintenanceNotificationStatus status,
      MaintenanceNotificationEntity maintenanceNotificationEntity
  ) {
    return switch (status) {
      case ENTER_DISTANCE -> {
        if (NumberOps.isNotDigits(text)) {
          yield EnterMaintenanceNotificationInformationResultType.INCORRECT_DISTANCE;
        }
        long distance = Long.parseLong(text);
        maintenanceNotificationEntity.setDistance(maintenanceNotificationEntity.getAuto().getRun() + distance);
        yield EnterMaintenanceNotificationInformationResultType.SUCCESS_ENTER_DISTANCE;
      }
      case ENTER_MESSAGE -> {
        maintenanceNotificationEntity.setMessage(text);
        yield EnterMaintenanceNotificationInformationResultType.SUCCESS;
      }
      default -> throw new IllegalStateException("Incorrect maintenance notification status");

    };
  }

  /**
   * Найдет все уведомления для отправки.
   *
   * @param autoId Идентификатор автомобиля.
   * @param distance Дистанция.
   * @return Найденные уведомления.
   */
  public List<MaintenanceNotificationEntity> findAllToNotify(Integer autoId, Long distance) {
    return maintenanceNotificationRepository.findAllByAutoIdAndStatusAndDistanceIsLessThanEqual(
        autoId,
        MaintenanceNotificationStatus.FINISHED,
        distance
    );
  }

  /**
   * Сохранит уведомления после отправки.
   *
   * @param maintenanceNotificationEntity Уведомления.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void saveAfterSendNotification(MaintenanceNotificationEntity maintenanceNotificationEntity) {
    maintenanceNotificationEntity.setStatus(MaintenanceNotificationStatus.SENT);
    maintenanceNotificationRepository.save(maintenanceNotificationEntity);
  }

  @RequiredArgsConstructor
  private enum EnterMaintenanceNotificationInformationResultType {
    /**
     * Успешно введенная дистанция.
     */
    SUCCESS_ENTER_DISTANCE(true, """
        \uD83D\uDEE0 Уведомление сервисного обслуживания
        
        Введите краткое описание о чем уведомить, пример:
        Замена масла
        Замена тормозных колодок
        Шиномонтаж
        
        \uD83D\uDC47 Напишите описание:"""),

    /**
     * Успешно.
     */
    SUCCESS(true, "✅ Уведомление добавлено."),

    /**
     * Некорректно введенная дистанция.
     */
    INCORRECT_DISTANCE(false, """
        \uD83E\uDD14Кажется, пробег введён неверно
        
        Введите число километров, например: 608 или 120500.""");

    /**
     * Признак успешности.
     */
    private final boolean success;

    /**
     * Сообщение.
     */
    private final String message;

  }
}
