package org.mizgir.telegram.auto.bot.tg;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.mizgir.telegram.auto.bot.configuration.property.TelegramBotConfigProperties;
import org.mizgir.telegram.auto.bot.entity.AutoEntity;
import org.mizgir.telegram.auto.bot.entity.UserActionStateEntity.ActionType;
import org.mizgir.telegram.auto.bot.model.CreateDataResult;
import org.mizgir.telegram.auto.bot.model.EnterResult;
import org.mizgir.telegram.auto.bot.model.KeyboardData;
import org.mizgir.telegram.auto.bot.model.MessageKeyboardData;
import org.mizgir.telegram.auto.bot.model.MessageKeyboardData.MessageKeyboardType;
import org.mizgir.telegram.auto.bot.model.TelegramSimpleMessage;
import org.mizgir.telegram.auto.bot.service.AutoService;
import org.mizgir.telegram.auto.bot.service.ExpensesService;
import org.mizgir.telegram.auto.bot.service.InfoService;
import org.mizgir.telegram.auto.bot.service.MaintenanceNotificationService;
import org.mizgir.telegram.auto.bot.service.MaintenanceService;
import org.mizgir.telegram.auto.bot.service.RefuelService;
import org.mizgir.telegram.auto.bot.service.UserActionStateService;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.starter.SpringLongPollingBot;
import org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import tools.jackson.databind.ObjectMapper;

/**
 * Telegram bot - паспорт автомобиля.
 *
 * @author Ирина Мизгир
 * @date 03.10.2026 18:28
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramAutoBot extends DefaultLongPollingUpdateConsumer implements SpringLongPollingBot {

  private final TelegramBotConfigProperties configProperties;

  private final TelegramClient telegramClient;

  private final ObjectMapper objectMapper;

  private final AutoService autoService;

  private final UserActionStateService userActionStateService;

  private final RefuelService refuelService;

  private final MaintenanceService maintenanceService;

  private final ExpensesService expensesService;

  private final InfoService infoService;

  private final MaintenanceNotificationService maintenanceNotificationService;

  @Override
  public void consume(Update update) {
    log.info("onUpdateReceived");
    if (update.hasMessage() && update.getMessage().hasText()) {
      String text = update.getMessage().getText();
      if (StringUtils.isNotBlank(text)) {
        if (Command.isCommand(text)) {
          onCommand(update, text);
        } else {
          onEnterData(update, text);
        }
      }
    } else if (update.hasCallbackQuery()) {
      onCallback(update);
    }
  }

  /**
   * Обработка команд.
   *
   * @param update Обновление от телеграм бота.
   * @param text Сообщения.
   */
  private void onCommand(Update update, String text) {
    Command command = Command.fromCommandName(StringUtils.substringAfter(text, Command.COMMAND_PREFIX));
    switch (command) {
      case START -> onStart(update);
      case REFUEL -> onRefuel(update);
      case SERVICE -> onMaintenance(update);
      case COSTS -> onCosts(update);
      case INFO -> onInfo(update);
    }
  }

  /**
   * Обработчик ввода данных.
   *
   * @param update Обновление от телеграм бота.
   * @param text Сообщения.
   */
  private void onEnterData(Update update, String text) {
    Long id = getUserId(update);
    ActionType type = userActionStateService.findActionTypeById(id);
    switch (type) {
      case REGISTER_AUTO -> onRegisterAutoMessage(id, text, update);
      case ENTER_REFUEL -> onEnterRefuelAutoMassage(id, text, update);
      case ENTER_MAINTENANCE -> onEnterMaintenanceAutoMassage(id, text, update);
      case ENTER_EXPENSES -> onEnterExpensesAutoMassage(id, text, update);
      case ENTER_INFO_BY_PERIOD -> onEnterInfoByPeriodAutoMassage(id, text, update);
      case ENTER_INFO_BY_YEAR -> onEnterInfoByYearAutoMassage(id, text, update);
      case ENTER_INFO_BY_MONTH -> onEnterInfoByMonthAutoMassage(id, text, update);
      case ENTER_INFO_BY_DAY -> onEnterInfoByDayAutoMassage(id, text, update);
      case ENTER_MAINTENANCE_NOTIFICATION -> onEnterMaintenanceNotificationMassage(id, text, update);
      case DEFAULT -> throw new IllegalStateException("Illegal action type");
    }
  }


  /**
   * Обработчик для нажатия кнопок.
   *
   * @param update Обновление от телеграм бота.
   */
  private void onCallback(Update update) {
    CallbackQuery callbackQuery = update.getCallbackQuery();
    String data = callbackQuery.getData();
    if (StringUtils.isNotEmpty(data)) {
      MessageKeyboardData messageKeyboardData = objectMapper.readValue(data, MessageKeyboardData.class);
      if (messageKeyboardData != null) {
        Long userId = callbackQuery.getFrom().getId();
        switch (messageKeyboardData.type()) {
          case REGISTER -> onRegister(userId, callbackQuery);
          case INFO_BY_PERIOD -> onInfoByPeriod(userId, callbackQuery);
          case INFO_BY_YEAR -> onInfoByYear(userId, callbackQuery);
          case INFO_BY_MONTH -> onInfoByMonth(userId, callbackQuery);
          case INFO_BY_DAY -> onInfoByDay(userId, callbackQuery);
          case M_NOTIFICATION -> onMaintenanceNotification(update, userId, messageKeyboardData.data());
        }
        //TODO обработка callbackQuery (что бы не светилась как Ёлка).
      }
    }
  }


  /**
   * Обработка кнопки регистрации.
   *
   * @param userId Идентификатор пользователя.
   * @param callbackQuery Обратный вызов после нажатия кнопки.
   */
  private void onRegister(Long userId, CallbackQuery callbackQuery) {
    String userName = callbackQuery.getFrom().getUserName();
    autoService.create(userId, userName);
    SendMessage sendMessage = SendMessage.builder()
        .chatId(callbackQuery.getMessage().getChatId())
        .text("""
            \uD83D\uDE97 Добавим автомобиль
            
            Введите марку и модель одним сообщением.
            Например: Toyota Camry, Ford GT, Lada Vesta.
            
            \uD83D\uDC47 Напишите марку и модель:""")
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработка кнопки статистика за период.
   *
   * @param userId Идентификатор пользователя.
   * @param callbackQuery Обратный вызов после нажатия кнопки.
   */
  private void onInfoByPeriod(Long userId, CallbackQuery callbackQuery) {
    infoService.createByPeriod(userId);
    SendMessage sendMessage = SendMessage.builder()
        .chatId(callbackQuery.getMessage().getChatId())
        .text("""
            \uD83D\uDCC5С какого дня показать статистику?
            
            Введите дату начала периода в формате ДД.ММ.ГГГГ.
            Например: 01.10.2026.
            
            \uD83D\uDC47Ждём дату:""")
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработка кнопки статистика за год.
   *
   * @param userId Идентификатор пользователя.
   * @param callbackQuery Обратный вызов после нажатия кнопки.
   */
  private void onInfoByYear(Long userId, CallbackQuery callbackQuery) {
    infoService.createByYear(userId);
    SendMessage sendMessage = SendMessage.builder()
        .chatId(callbackQuery.getMessage().getChatId())
        .text("""
            \uD83D\uDCC5 За какой год показать статистику?
            
            Введите год в формате ГГГГ.
            Например: 2026.
            
            \uD83D\uDC47Ждём год:""")
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработка кнопки статистика за месяц.
   *
   * @param userId Идентификатор пользователя.
   * @param callbackQuery Обратный вызов после нажатия кнопки.
   */
  private void onInfoByMonth(Long userId, CallbackQuery callbackQuery) {
    infoService.createByMonth(userId);
    SendMessage sendMessage = SendMessage.builder()
        .chatId(callbackQuery.getMessage().getChatId())
        .text("""
            За какой месяц показать статистику?
            
            Введите месяц числом от 1 до 12.
            Например: 6 — это июнь.
            
            \uD83D\uDC47Ждём месяц:""")
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработка кнопки статистика за день.
   *
   * @param userId Идентификатор пользователя.
   * @param callbackQuery Обратный вызов после нажатия кнопки.
   */
  private void onInfoByDay(Long userId, CallbackQuery callbackQuery) {
    infoService.createByDay(userId);
    SendMessage sendMessage = SendMessage.builder()
        .chatId(callbackQuery.getMessage().getChatId())
        .text("""
            \uD83D\uDCC5 За какой день показать статистику?
            
            Введите дату в формате ДД.ММ.ГГГГ.
            Например: 01.10.2026.
            
            \uD83D\uDC47Ждём дату:""")
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработка кнопки уведомления СО.
   *
   * @param userId Идентификатор пользователя.
   * @param data Данные с кнопки.
   */
  private void onMaintenanceNotification(Update update, Long userId, @Nullable KeyboardData data) {
    if (data != null) {
      sendDataResultMessage(
          update.getCallbackQuery().getMessage().getChatId(),
          maintenanceNotificationService.create(userId, data.id()));
    }

  }

  /**
   * Обработчик для внесенных данных регистрации.
   *
   * @param telegramUserId Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onRegisterAutoMessage(Long telegramUserId, String text, Update update) {
    sendEnterResultMessage(update, autoService.enterAutoData(telegramUserId, text));
  }

  /**
   * Обработчик для внесенных данных заправки.
   *
   * @param telegramUserId Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterRefuelAutoMassage(Long telegramUserId, String text, Update update) {
    sendEnterResultMessage(update, refuelService.enterRefuelData(telegramUserId, text));
  }

  /**
   * Обработчик для внесенных данных СО.
   *
   * @param telegramUserId Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterMaintenanceAutoMassage(Long telegramUserId, String text, Update update) {
    sendEnterResultMessage(update, maintenanceService.enterMaintenanceData(telegramUserId, text));
  }

  /**
   * Обработчик для внесенных данных расхода.
   *
   * @param telegramUserId Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterExpensesAutoMassage(Long telegramUserId, String text, Update update) {
    sendEnterResultMessage(update, expensesService.enterExpensesData(telegramUserId, text));
  }

  /**
   * Обработчик для внесенных данных статистики за период.
   *
   * @param id Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterInfoByPeriodAutoMassage(Long id, String text, Update update) {
    sendEnterResultMessage(update, infoService.enterInfoReportDataByPeriod(id, text));
  }

  /**
   * Обработчик для внесенных данных статистики за год.
   *
   * @param id Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterInfoByYearAutoMassage(Long id, String text, Update update) {
    sendEnterResultMessage(update, infoService.enterInfoReportDataByYear(id, text));
  }

  /**
   * Обработчик для внесенных данных статистики за месяц.
   *
   * @param id Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterInfoByMonthAutoMassage(Long id, String text, Update update) {
    sendEnterResultMessage(update, infoService.enterInfoReportDataByMonth(id, text));
  }

  /**
   * Обработчик для внесенных данных статистики за день.
   *
   * @param id Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterInfoByDayAutoMassage(Long id, String text, Update update) {
    sendEnterResultMessage(update, infoService.enterInfoReportDataByDay(id, text));
  }

  /**
   * Обработчик уведомлений СО.
   *
   * @param id Идентификатор пользователя.
   * @param text Сообщение пользователя.
   * @param update Обновление от телеграм бота.
   */
  private void onEnterMaintenanceNotificationMassage(Long id, String text, Update update) {
    sendEnterResultMessage(update, maintenanceNotificationService.enterMaintenanceNotificationData(id, text));
  }

  /**
   * Отправит сообщение с результатом ввода данных.
   *
   * @param update Обновление от телеграм бота.
   * @param result Результат ввода данных.
   */
  private void sendEnterResultMessage(Update update, EnterResult result) {
    SendMessage sendMessage = SendMessage.builder()
        .chatId(update.getMessage().getChatId())
        .text(result.message())
        .replyMarkup(createKeyBoard(result))
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработчик для запуска бота.
   *
   * @param update Обновление от телеграм бота.
   */
  private void onStart(Update update) {
    SendMessage sendMessage = autoService.findByUserIdAndFinished(getUserId(update))
        .map(autoEntity -> createRegistredAutoSendMessage(autoEntity, update))
        .orElseGet(() -> createNotRegistredAutoSendMessage(update));

    sendTelegramMessage(sendMessage);
  }

  private SendMessage createRegistredAutoSendMessage(AutoEntity autoEntity, Update update) {
    return SendMessage.builder()
        .chatId(update.getMessage().getChatId())
        .text("""
            Привет!👋
            Ваш цифровой паспорт автомобиля уже создан:
            
            🚗 %s, %d
            Пробег: %d км
            
            Что я умею:
            📂 Хранить данные авто.
            📅 Напоминать об окончании срока страховки и техосмотра.
            🛠 Вести электронную сервисную книжку (историю ТО и замен).
            💰 Считать расходы на бензин и ремонт.
            
            Чтобы открыть профиль и продолжить, нажмите команды ниже:
            
            %s
            """
            .formatted(
                autoEntity.getName(),
                autoEntity.getYear().getValue(),
                autoEntity.getRun(),
                Command.getCommandsAsString()
            ))
        .build();
  }

  private SendMessage createNotRegistredAutoSendMessage(Update update) {
    return SendMessage.builder()
        .chatId(update.getMessage().getChatId())
        .text("""
            Привет! Я – ваш цифровой паспорт автомобиля. Помогу держать всю важную информацию о машине в одном месте и вовремя напомню о главном. Что я умею:
            📂 Хранить данные авто.
            📅 Напоминать об окончании срока страховки и техосмотра.
            🛠 Вести электронную сервисную книжку (историю ТО и замен).
            💰 Считать расходы на бензин и ремонт.
            Чтобы начать работу и создать профиль автомобиля, нажмите кнопку ниже:""")
        .replyMarkup(createRegisterKeyBoard())
        .build();
  }

  private InlineKeyboardMarkup createRegisterKeyBoard() {
    return InlineKeyboardMarkup.builder()
        .keyboardRow(new InlineKeyboardRow(createKeyboardButton(MessageKeyboardType.REGISTER)))
        .build();
  }

  private InlineKeyboardButton createKeyboardButton(MessageKeyboardType messageKeyboardType) {
    return InlineKeyboardButton.builder()
        .text(messageKeyboardType.getMessage())
        .callbackData(createRegisterCallbackData(messageKeyboardType))
        .build();
  }

  /**
   * Создание данных клавиатуры бота.
   *
   * @return Данные с клавиатуры бота.
   */
  private String createRegisterCallbackData(MessageKeyboardType messageKeyboardType) {
    return objectMapper.writeValueAsString(new MessageKeyboardData(messageKeyboardType, null));
  }

  /**
   * Создание данных клавиатуры бота (для кнопки СО).
   *
   * @return Данные с клавиатуры бота.
   */
  private String createRegisterCallbackData(
      MessageKeyboardType messageKeyboardType,
      KeyboardData keyboardData
  ) {
    return objectMapper.writeValueAsString(new MessageKeyboardData(messageKeyboardType, keyboardData));
  }

  private InlineKeyboardMarkup createKeyBoard(EnterResult enterResult) {
    List<InlineKeyboardButton> buttons = enterResult.types()
        .stream()
        .map(messageKeyboardType -> createKeyboardButton(
            messageKeyboardType,
            enterResult.keyboardData()
        ))
        .toList();

    return InlineKeyboardMarkup.builder()
        .keyboardRow(new InlineKeyboardRow(buttons))
        .build();
  }

  private InlineKeyboardButton createKeyboardButton(MessageKeyboardType messageKeyboardType,
      KeyboardData keyboardData) {
    return InlineKeyboardButton.builder()
        .text(messageKeyboardType.getMessage())
        .callbackData(createRegisterCallbackData(messageKeyboardType, keyboardData))
        .build();
  }

  private InlineKeyboardMarkup createKeyBoard(Set<MessageKeyboardType> messageKeyboardTypes) {
    List<InlineKeyboardButton> buttons = messageKeyboardTypes.stream()
        .map(this::createKeyboardButton)
        .toList();

    return InlineKeyboardMarkup.builder()
        .keyboardRow(new InlineKeyboardRow(buttons))
        .build();
  }

  private void sendTelegramMessage(SendMessage sendMessage) {
    try {
      telegramClient.execute(sendMessage);
    } catch (TelegramApiException e) {
      log.error("Error on send message", e);
      throw new RuntimeException(e);
    }
  }

  /**
   * Обработчик для внесения данных заправки.
   *
   * @param update Обновление от телеграм бота.
   */
  private void onRefuel(Update update) {
    sendDataResultMessage(update.getMessage().getChatId(), refuelService.create(getUserId(update)));
  }

  /**
   * Получает идентификатор пользователя.
   *
   * @param update Обновление от телеграм бота.
   * @return Идентификатор пользователя
   */
  private @NonNull Long getUserId(Update update) {
    return update.getMessage().getFrom().getId();
  }

  /**
   * Обработчик для внесения данных CO.
   *
   * @param update Обновление от телеграм бота.
   */
  private void onMaintenance(Update update) {
    sendDataResultMessage(update.getMessage().getChatId(), maintenanceService.create(getUserId(update)));
  }

  /**
   * Обработчик для внесения данных о расходах.
   *
   * @param update Обновление от телеграм бота.
   */
  private void onCosts(Update update) {
    sendDataResultMessage(update.getMessage().getChatId(), expensesService.create(getUserId(update)));
  }

  /**
   * Отправит сообщение по данным.
   *
   * @param chatId идентификатор чата.
   * @param createDataResult объект результата данных.
   */
  private void sendDataResultMessage(Long chatId, CreateDataResult createDataResult) {
    SendMessage sendMessage = SendMessage.builder()
        .chatId(chatId)
        .text(createDataResult.message())
        .replyMarkup(createKeyBoard(createDataResult.types()))
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Отправит простое текстовое сообщение.
   *
   * @param message Сообщение.
   */
  public void sendSimpleMessage(TelegramSimpleMessage message) {
    SendMessage sendMessage = SendMessage.builder()
        .chatId(message.chatId())
        .text(message.message())
        .build();
    sendTelegramMessage(sendMessage);
  }

  /**
   * Обработчик для внесения данных статистики.
   *
   * @param update Обновление от телеграм бота.
   */
  private void onInfo(Update update) {
    sendDataResultMessage(update.getMessage().getChatId(), infoService.getDataResult(getUserId(update)));
  }


  @Override
  public String getBotToken() {
    return configProperties.token();
  }

  @Override
  public LongPollingUpdateConsumer getUpdatesConsumer() {
    return this;
  }

  /**
   * Команды для бота.
   */
  private enum Command {

    /**
     * Начало диалога бота.
     */
    START,

    /**
     * Заправка автомобиля.
     */
    REFUEL,

    /**
     * Сервисное обслуживание автомобиля.
     */
    SERVICE,

    /**
     * Расходы на автомобиль.
     */
    COSTS,

    /**
     * Статистика.
     */
    INFO;

    private static final String COMMAND_PREFIX = "/";

    /**
     * Проверка, что сообщения является командой.
     *
     * @param message Сообщение.
     * @return Результат проверки.
     */
    private static boolean isCommand(String message) {
      if (Strings.CS.startsWith(message, COMMAND_PREFIX)) {
        String commandName = StringUtils.substringAfter(message, COMMAND_PREFIX);
        return Stream.of(values())
            .map(Enum::name)
            .anyMatch(commandName::equalsIgnoreCase);
      }
      return false;
    }

    /**
     * Получение объекта команды по имени команды.
     *
     * @param commandName Имя команды.
     * @return Объект команды.
     */
    private static Command fromCommandName(String commandName) {
      return Stream.of(values())
          .filter(command -> command.name().equalsIgnoreCase(commandName))
          .findFirst()
          .orElseThrow(() -> new UnknownCommandException("Неизвестная команда: " + commandName));
    }

    /**
     * Получение команд как строки.
     *
     * @return Строку.
     */
    private static String getCommandsAsString() {
      return Stream.of(values())
          .filter(command -> ObjectUtils.notEqual(command, Command.START))
          .map(command -> COMMAND_PREFIX + command.name().toLowerCase())
          .collect(Collectors.joining("\n"));
    }

  }

  /**
   * Исключение при неизвестной команде.
   */
  private static class UnknownCommandException extends RuntimeException {

    private UnknownCommandException(String message) {
      super(message);
    }
  }
}
