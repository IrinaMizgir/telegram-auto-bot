package org.mizgir.telegram.auto.bot.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.mizgir.telegram.auto.bot.entity.AutoEntity;
import org.mizgir.telegram.auto.bot.entity.MaintenanceEntity;
import org.mizgir.telegram.auto.bot.entity.MaintenanceEntity.MaintenanceStatus;
import org.mizgir.telegram.auto.bot.entity.UserActionStateEntity.ActionType;
import org.mizgir.telegram.auto.bot.factory.DataResultFactory;
import org.mizgir.telegram.auto.bot.model.CreateDataResult;
import org.mizgir.telegram.auto.bot.model.EnterResult;
import org.mizgir.telegram.auto.bot.model.KeyboardData;
import org.mizgir.telegram.auto.bot.model.MessageKeyboardData.MessageKeyboardType;
import org.mizgir.telegram.auto.bot.repository.MaintenanceRepository;
import org.mizgir.telegram.auto.bot.util.BigDecimalUtils;
import org.mizgir.telegram.auto.bot.util.NumberOps;
import org.mizgir.telegram.auto.bot.util.StringOps;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Сервис для работы с СО.
 *
 * @author Ирина Мизгир
 * @date 12.10.2026 21:49
 */
@Service
@RequiredArgsConstructor
public class MaintenanceService {

  private final AutoService autoService;

  private final MaintenanceRepository maintenanceRepository;

  private final UserActionStateService userActionStateService;

  private final DataResultFactory dataResultFactory;

  /**
   * Создание новой записи СО.
   *
   * @param telegramUserId Идентификатор пользователя.
   * @return true - если начат новый процесс СО.
   */
  @Transactional
  public CreateDataResult create(Long telegramUserId) {
    Optional<AutoEntity> autoEntity = autoService.findByUserIdAndFinished(telegramUserId);
    if (autoEntity.isEmpty()) {
      return dataResultFactory.createInvalid();
    }
    userActionStateService.changeActionTypeById(telegramUserId, ActionType.ENTER_MAINTENANCE);
    autoEntity.ifPresent(this::upsertMaintenance);

    return dataResultFactory.createValid("""
        \uD83D\uDD27 Сервисное обслуживание
        
        Введите текущий пробег автомобиля в километрах.
        Например: 608 или 120500.
        
        \uD83D\uDC47Напишите пробег:""");
  }

  /**
   * Создание записи о СО.
   *
   * @param autoEntity Автомобиль, для которого создаётся запись о СО.
   */
  private void upsertMaintenance(AutoEntity autoEntity) {
    maintenanceRepository.findByAutoIdAndStatusNot(autoEntity.getId(), MaintenanceStatus.FINISHED)
        .ifPresentOrElse(maintenanceEntity -> onUpsertOnFindMaintenance(maintenanceEntity, autoEntity),
            () -> create(autoEntity));
  }

  /**
   * Обрабатывает найденную существующую запись о СО.
   *
   * @param maintenanceEntity Найденная существующая запись о СО.
   * @param autoEntity Автомобиль, для которого создаётся запись о СО.
   */
  private void onUpsertOnFindMaintenance(MaintenanceEntity maintenanceEntity, AutoEntity autoEntity) {
    if (!MaintenanceStatus.ENTER_RUN.equals(maintenanceEntity.getStatus())) {
      maintenanceRepository.delete(maintenanceEntity);
      create(autoEntity);
    }
  }

  /**
   * Создаёт новую запись о СО для указанного автомобиля и сохраняет её в репозитории.
   *
   * @param autoEntity Автомобиль, для которого создаётся запись о СО.
   */
  private void create(AutoEntity autoEntity) {
    MaintenanceEntity maintenanceEntity = new MaintenanceEntity();
    maintenanceEntity.setAuto(autoEntity);
    maintenanceRepository.save(maintenanceEntity);
  }

  /**
   * Ввод информации заправки. MaintenanceStatus
   *
   * @param telegramUserId Идентификатор пользователя.
   * @param text Введенные данные заправки в виде текста.
   * @return Результат.
   */
  public EnterResult enterMaintenanceData(Long telegramUserId, String text) {

    AutoEntity autoEntity = autoService.getByUserId(telegramUserId);
    MaintenanceEntity maintenanceEntity = maintenanceRepository.getByAutoIdAndStatusNot(autoEntity.getId(),
        MaintenanceStatus.FINISHED);
    MaintenanceStatus status = maintenanceEntity.getStatus();
    EnterMaintenanceInformationResultType resultType = trySetNewData(text, status, autoEntity, maintenanceEntity);

    if (resultType.success) {
      maintenanceEntity.setAuto(autoEntity);
      MaintenanceStatus nextStatus = MaintenanceStatus.getNextStatus(status);
      maintenanceEntity.setStatus(nextStatus);
      maintenanceRepository.save(maintenanceEntity);

      if (EnterMaintenanceInformationResultType.SUCCESS.equals(resultType)) {

        var maintenanceInfoStringBuilder = new StringBuilder();
        if (maintenanceEntity.getRun() != null) {
          maintenanceInfoStringBuilder
              .append("\n\uD83D\uDEE3Пробег: ")
              .append(autoEntity.getRun())
              .append(" км.");
        }
        if (StringUtils.isNoneEmpty(maintenanceEntity.getDescription())) {
          maintenanceInfoStringBuilder.append("\n\uD83D\uDEE0Выполненные работы: ")
              .append(maintenanceEntity.getDescription())
              .append(".");
        }
        if (maintenanceEntity.getCost() != null) {
          maintenanceInfoStringBuilder.append("\n\uD83D\uDCB5Стоимость:  ")
              .append(maintenanceEntity.getCost())
              .append(" BYN.");
        }

        return new EnterResult(
            true,
            resultType.message + maintenanceInfoStringBuilder,
            Collections.singleton(MessageKeyboardType.M_NOTIFICATION),
            new KeyboardData(maintenanceEntity.getId())
        );
      }
    }
    return new EnterResult(resultType.success, resultType.message);
  }

  private @NonNull EnterMaintenanceInformationResultType trySetNewData(
      String text,
      MaintenanceStatus status,
      AutoEntity autoEntity,
      MaintenanceEntity maintenanceEntity
  ) {
    return switch (status) {
      case ENTER_RUN -> {
        if (NumberOps.isNotDigits(text)) {
          yield EnterMaintenanceInformationResultType.INCORRECT_RUN;
        }

        long run = Long.parseLong(text);
        if (run < autoEntity.getRun()) {
          yield EnterMaintenanceInformationResultType.INCORRECT_RUN_LESS;
        }
        maintenanceEntity.setDistance(run - autoEntity.getRun());
        maintenanceEntity.setRun(run);

        yield EnterMaintenanceInformationResultType.SUCCESS_ENTER_RUN;

      }
      case ENTER_DESCRIPTION -> {
        maintenanceEntity.setDescription(text);
        yield EnterMaintenanceInformationResultType.SUCCESS_ENTER_DESCRIPTION;
      }

      case ENTER_COST -> {
        String normalizedText = StringOps.replaceCommaToDot(text);
        if (NumberOps.isNotParsable(normalizedText)) {
          yield EnterMaintenanceInformationResultType.INCORRECT_COST_NOT_NUMBER;
        }

        double doubleCost = Double.parseDouble(normalizedText);
        if (doubleCost <= 0) {
          yield EnterMaintenanceInformationResultType.INCORRECT_COST_NEGATIVE;
        }

        maintenanceEntity.setCost(BigDecimalUtils.valueOf(doubleCost));
        autoEntity.setRun(maintenanceEntity.getRun());
        yield EnterMaintenanceInformationResultType.SUCCESS;

      }
      default -> throw new IllegalStateException("Incorrect maintenance status");
    };
  }

  /**
   * Получение общей суммы за СО.
   *
   * @param autoEntity Сущность автомобиля.
   * @return Сумма расхода за СО.
   */
  public BigDecimal getSumByAuto(AutoEntity autoEntity) {

    BigDecimal bigDecimal = maintenanceRepository.sumCostsByAuto(autoEntity);
    if (bigDecimal == null) {
      return BigDecimal.ZERO;
    }
    return bigDecimal;
  }

  /**
   * Получение суммарной информации о расходах на СО за период.
   *
   * @param autoEntity Сущность автомобиля.
   * @return Суммарная информация о расходах на СО за период.
   */
  public BigDecimal getMaintenanceSummaryByAutoAndPeriod(AutoEntity autoEntity, LocalDate startDate,
      LocalDate endDate) {
    BigDecimal bigDecimal = maintenanceRepository.sumCostsByAutoBetweenCreationDate(autoEntity, startDate, endDate);
    if (bigDecimal == null) {
      return BigDecimal.ZERO;
    }
    return bigDecimal;
  }

  /**
   * Получение "СО" по идентификатору.
   *
   * @param id Идентификатор СО.
   * @return Найденное "СО" по идентификатору.
   */
  public MaintenanceEntity getById(Integer id) {
    return maintenanceRepository.findById(id).orElseThrow();
  }

  /**
   * Тип результата ввода информации.
   */
  @RequiredArgsConstructor
  private enum EnterMaintenanceInformationResultType {

    /**
     * Успешно введен пробег.
     */
    SUCCESS_ENTER_RUN(true, """
        \uD83D\uDEE0 Сервисные работы
        
        Введите краткое описание выполненных работ:
        • что заменили
        • что отремонтировали
        • какие услуги оказали
        
        Примеры:
        Замена масла
        Замена тормозных колодок
        Шиномонтаж
        
        \uD83D\uDC47 Напишите описание:"""),

    /**
     * Успешно введена описание работ СО.
     */
    SUCCESS_ENTER_DESCRIPTION(true, """
        \uD83D\uDCB5 Стоимость сервисных работ
        
        Укажите сумму в белорусских рублях (BYN).
        Например: 50.00 или 50.
        
        \uD83D\uDC47 Напишите стоимость работ:"""),

    /**
     * Успешно.
     */
    SUCCESS(true, "✅ Сервисное обслуживание добавлено"),

    /**
     * Некорректный пробег.
     */
    INCORRECT_RUN(false, """
        \uD83E\uDD14Кажется, пробег введён неверно
        
        Введите число километров, например: 608 или 120500."""),

    /**
     * Некорректный пробег (пробег меньше предыдущего).
     */
    INCORRECT_RUN_LESS(false, """
        \uD83E\uDD14Кажется, пробег введён неверно
        Введенный пробег меньше чем предыдущий.
        Введите число километров, например: 608 или 120500."""),

    /**
     * Некорректная стоимость СО.
     */
    INCORRECT_COST(false, """
        \uD83D\uDE42Похоже, стоимость не распозналась
        
        Введите сумму в BYN — просто число, больше нуля.
        Например: 55.00 или 120.50.
        
        \uD83D\uDC47 Попробуем ещё раз?"""),

    /**
     * Некорректная стоимость СО (не число).
     */
    INCORRECT_COST_NOT_NUMBER(false, """
        \uD83D\uDE42Похоже, стоимость не распозналась
        
         не является числом
        Введите сумму в BYN — просто число, больше нуля.
        Например: 55.00 или 120.50.
        
        \uD83D\uDC47 Попробуем ещё раз?"""),

    /**
     * Некорректная стоимость СО (число равно 0 или негативное).
     */
    INCORRECT_COST_NEGATIVE(false, """
        \uD83D\uDE42Похоже, стоимость не распозналась
        
         Число не должно быть негативным или нулём
        Введите сумму в BYN — просто число, больше нуля.
        Например: 55.00 или 120.50.
        
        \uD83D\uDC47 Попробуем ещё раз?""");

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


