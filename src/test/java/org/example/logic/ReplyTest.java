package org.example.logic;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Тесты ответа бота {@link Reply}: текст, кнопки и неизменяемость списка кнопок.
 */
class ReplyTest {

    /** Кнопка «Добавить в список» для тестов. */
    private final Button addButton = new Button("Добавить в список: 1", "save:1");

    /**
     * Ответ без кнопок хранит текст и пустой список кнопок.
     */
    @Test
    void replyWithoutButtons() {
        Reply reply = new Reply("Привет");

        Assertions.assertEquals("Привет", reply.text());
        Assertions.assertEquals(List.of(), reply.buttons());
    }

    /**
     * Ответ с кнопками хранит текст и кнопки в том порядке, в котором их передали.
     */
    @Test
    void replyWithButtons() {
        Button second = new Button("Добавить в список: 2", "save:2");

        Reply reply = new Reply("Найдено", List.of(addButton, second));

        Assertions.assertEquals("Найдено", reply.text());
        Assertions.assertEquals(List.of(addButton, second), reply.buttons());
    }

    /**
     * Ответ хранит копию списка кнопок: изменение исходного списка после создания ответа
     * не меняет ответ.
     */
    @Test
    void replyCopiesButtons() {
        List<Button> buttons = new ArrayList<>(List.of(addButton));
        Reply reply = new Reply("Найдено", buttons);

        buttons.clear();

        Assertions.assertEquals(List.of(addButton), reply.buttons());
    }

    /**
     * Список кнопок ответа нельзя изменить снаружи: попытка добавить кнопку вызывает
     * {@link UnsupportedOperationException}, а кнопки остаются прежними.
     */
    @Test
    void replyButtonsAreImmutable() {
        Reply reply = new Reply("Найдено", List.of(addButton));

        UnsupportedOperationException exception = Assertions.assertThrows(UnsupportedOperationException.class,
                () -> reply.buttons().add(new Button("Лишняя", "x")));

        Assertions.assertNull(exception.getMessage());
        Assertions.assertEquals(List.of(addButton), reply.buttons());
    }

    /**
     * Кнопки с одинаковыми надписью и действием равны, с разными действиями — нет.
     */
    @Test
    void buttonEquality() {
        Assertions.assertEquals(new Button("Добавить в список: 1", "save:1"), addButton);
        Assertions.assertNotEquals(new Button("Добавить в список: 1", "save:2"), addButton);
    }
}
