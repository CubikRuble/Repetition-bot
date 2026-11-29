package org.example.telegram;

import java.util.ArrayList;
import java.util.List;
import org.example.Environment;
import org.example.logic.BotLogic;
import org.example.logic.Button;
import org.example.logic.Reply;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

/**
 * Telegram-адаптер: принимает обновления от Telegram (сообщения и нажатия кнопок), передаёт их
 * в логику бота и отправляет полученный ответ в тот же чат. Кнопки из ответа логики превращаются
 * в inline-кнопки Telegram. Вся работа с Telegram API сосредоточена здесь.
 */
public class TelegramBot extends TelegramLongPollingBot {

    /** Имя бота, зарегистрированное в Telegram. */
    private static final String BOT_USERNAME = "BOT_USERNAME";

    /** Название переменной окружения, в которой хранится токен бота. */
    private static final String BOT_TOKEN_ENV_VAR = "BOT_TOKEN";

    /** Логика диалога, которой адаптер передаёт тексты сообщений. */
    private final BotLogic botLogic;

    /**
     * Создаёт адаптер для переданной логики бота.
     * @param botLogic логика диалога
     * @param options настройки подключения к Telegram, в том числе прокси
     */
    public TelegramBot(BotLogic botLogic, DefaultBotOptions options) {
        super(options);
        this.botLogic = botLogic;
    }

    /**
     * Возвращает имя бота в Telegram.
     * @return имя пользователя бота
     */
    @Override
    public String getBotUsername() {
        return BOT_USERNAME;
    }

    /**
     * Считывает и возвращает API-токен бота из переменной окружения.
     * @return токен доступа Telegram API
     * @throws IllegalStateException если переменная окружения BOT_TOKEN не задана или пуста
     */
    @Override
    public String getBotToken() {
        return new Environment().require(BOT_TOKEN_ENV_VAR);
    }

    /**
     * Обрабатывает входящее обновление: текстовое сообщение или нажатие кнопки. Ответ логики
     * отправляется в тот же чат. Список фильмов определяется отправителем, поэтому в групповом чате
     * у каждого участника свой список.
     * @param update данные о новом событии в Telegram
     */
    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            Message message = update.getMessage();
            long userId = message.getFrom() == null ? message.getChatId() : message.getFrom().getId();
            send(message.getChatId(), botLogic.handleMessage(userId, message.getText()));
        } else if (update.hasCallbackQuery()) {
            CallbackQuery query = update.getCallbackQuery();
            Reply reply = botLogic.handleButton(query.getFrom().getId(), query.getData());
            confirmButtonPress(query.getId());
            send(query.getMessage().getChatId(), reply);
        }
    }

    /**
     * Отправляет ответ логики в чат; если у ответа есть кнопки, прикрепляет их под сообщением.
     * @param chatId идентификатор чата
     * @param reply ответ логики: текст и кнопки
     */
    private void send(long chatId, Reply reply) {
        SendMessage response = new SendMessage();
        response.setChatId(String.valueOf(chatId));
        response.setText(reply.text());
        if (!reply.buttons().isEmpty()) {
            response.setReplyMarkup(toKeyboard(reply.buttons()));
        }
        try {
            execute(response);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    /**
     * Превращает кнопки логики в клавиатуру под сообщением: одна кнопка в строке.
     * @param buttons кнопки из ответа логики
     * @return inline-клавиатура Telegram
     */
    private InlineKeyboardMarkup toKeyboard(List<Button> buttons) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (Button button : buttons) {
            InlineKeyboardButton telegramButton = new InlineKeyboardButton();
            telegramButton.setText(button.label());
            telegramButton.setCallbackData(button.action());
            rows.add(List.of(telegramButton));
        }
        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();
        keyboard.setKeyboard(rows);
        return keyboard;
    }

    /**
     * Сообщает Telegram, что нажатие кнопки получено: без этого у кнопки в приложении
     * продолжает крутиться индикатор загрузки.
     * @param callbackQueryId идентификатор нажатия
     */
    private void confirmButtonPress(String callbackQueryId) {
        AnswerCallbackQuery answer = new AnswerCallbackQuery();
        answer.setCallbackQueryId(callbackQueryId);
        try {
            execute(answer);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}
