package org.example;

import java.util.Optional;

/**
 * Доступ к переменным окружения, в которых хранятся настройки и секреты бота (токены, пароль базы данных).
 * Вынесен в отдельный класс, чтобы проверка «переменная задана» была в одном месте.
 */
public class Environment {

    /**
     * Читает обязательную переменную окружения.
     * @param name название переменной
     * @return значение переменной
     * @throws IllegalStateException если переменная не задана или состоит из пробелов
     */
    public String require(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Переменная окружения " + name + " не задана!");
        }
        return value;
    }

    /**
     * Читает необязательную переменную окружения.
     * @param name название переменной
     * @return значение переменной или пустой {@link Optional}, если она не задана или состоит из пробелов
     */
    public Optional<String> find(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value);
    }
}
