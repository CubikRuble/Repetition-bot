package org.example.logic;

import java.util.List;

/**
 * Ответ бота: текст сообщения и кнопки под ним. Кнопки копируются при создании, поэтому ответ
 * нельзя изменить снаружи.
 * @param text текст сообщения
 * @param buttons кнопки под сообщением; пустой список, если кнопок нет
 */
public record Reply(String text, List<Button> buttons) {

    /**
     * Создаёт ответ и сохраняет неизменяемую копию списка кнопок.
     * @param text текст сообщения
     * @param buttons кнопки под сообщением
     */
    public Reply {
        buttons = List.copyOf(buttons);
    }

    /**
     * Создаёт ответ без кнопок.
     * @param text текст сообщения
     */
    public Reply(String text) {
        this(text, List.of());
    }
}
