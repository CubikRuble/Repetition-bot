package org.example;

import org.example.catalog.KinopoiskCatalog;
import org.example.catalog.MovieCatalog;
import org.example.logic.BotLogic;
import org.example.storage.JdbcWatchlistStorage;
import org.example.storage.WatchlistStorage;
import org.example.telegram.BotOptionsFactory;
import org.example.telegram.TelegramBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

/**
 * Главный класс приложения: собирает слои бота (хранилище, каталог фильмов, логика,
 * Telegram-адаптер) и запускает бота. Все настройки берутся из переменных окружения.
 */
public class Main {

    /** Название переменной окружения с адресом PostgreSQL, например {@code jdbc:postgresql://localhost:5432/moviebot}. */
    private static final String DATABASE_URL_ENV_VAR = "DB_URL";

    /** Название переменной окружения с именем пользователя базы данных. */
    private static final String DATABASE_USER_ENV_VAR = "DB_USER";

    /** Название переменной окружения с паролем пользователя базы данных. */
    private static final String DATABASE_PASSWORD_ENV_VAR = "DB_PASSWORD";

    /** Название переменной окружения, в которой хранится токен API Кинопоиска. */
    private static final String KINOPOISK_TOKEN_ENV_VAR = "KINOPOISK_API_TOKEN";

    /**
     * Точка входа в программу. Подключается к базе данных, создаёт каталог, передаёт всё в логику
     * и регистрирует бота в Telegram.
     * @param args аргументы командной строки
     * @throws Exception если возникает ошибка при инициализации сессии TelegramBotsApi
     */
    public static void main(String[] args) throws Exception {
        Environment environment = new Environment();
        String kinopoiskToken = environment.require(KINOPOISK_TOKEN_ENV_VAR);
        WatchlistStorage storage = new JdbcWatchlistStorage(environment.require(DATABASE_URL_ENV_VAR),
                environment.require(DATABASE_USER_ENV_VAR), environment.require(DATABASE_PASSWORD_ENV_VAR));
        MovieCatalog catalog = new KinopoiskCatalog(kinopoiskToken);
        BotLogic botLogic = new BotLogic(storage, catalog);
        TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
        botsApi.registerBot(new TelegramBot(botLogic, new BotOptionsFactory().create(environment)));
        System.out.println("Бот запущен!");
    }
}
