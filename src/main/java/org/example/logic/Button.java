package org.example.logic;

/**
 * Кнопка под сообщением бота. Логика ничего не знает о Telegram: она описывает кнопку надписью
 * и строкой-действием, а адаптер превращает это в кнопку конкретной платформы и возвращает строку
 * в логику, когда пользователь нажал на кнопку.
 * @param label надпись на кнопке
 * @param action строка-действие, которую получит {@link BotLogic#handleButton(long, String)}
 */
public record Button(String label, String action) {
}
