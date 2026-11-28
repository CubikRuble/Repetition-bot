package org.example.storage;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Тесты ошибок подключения {@link JdbcWatchlistStorage}. Работающая база данных для них не нужна:
 * проверяется, что сбой превращается в понятное исключение.
 */
class JdbcWatchlistStorageConnectionTest {

    /** Адрес базы, которой не существует: на порту 1 никто не слушает. */
    private final String unreachableUrl = "jdbc:postgresql://localhost:1/moviebot";

    /**
     * Недоступный сервер базы данных превращается в {@link IllegalStateException} с понятным
     * сообщением, а не в проверяемое исключение JDBC.
     */
    @Test
    void unavailableDatabase() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class,
                () -> new JdbcWatchlistStorage(unreachableUrl, "moviebot", "secret"));

        Assertions.assertEquals("Не удалось подготовить базу данных " + unreachableUrl, exception.getMessage());
    }

    /**
     * Адрес неизвестной базы данных даёт то же исключение с тем же сообщением.
     */
    @Test
    void invalidUrl() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class,
                () -> new JdbcWatchlistStorage("jdbc:no-such-database:test", "user", "password"));

        Assertions.assertEquals("Не удалось подготовить базу данных jdbc:no-such-database:test",
                exception.getMessage());
    }
}
