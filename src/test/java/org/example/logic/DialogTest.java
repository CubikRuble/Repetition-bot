package org.example.logic;

import java.util.ArrayList;
import java.util.List;
import org.example.catalog.Movie;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Тесты диалога одного пользователя {@link Dialog}: смена состояния через проверку переходов
 * и хранение результатов поиска и счётчиков.
 */
class DialogTest {

    /** Фильм «Матрица» для тестов. */
    private final Movie matrix = new Movie(1, "Матрица", 1999, 8.5);

    /** Фильм «Аватар» для тестов. */
    private final Movie avatar = new Movie(2, "Аватар", 2009, 7.9);

    /** Проверяемый диалог; создаётся заново перед каждым тестом. */
    private Dialog dialog;

    /**
     * Создаёт новый диалог перед каждым тестом.
     */
    @BeforeEach
    void setUp() {
        dialog = new Dialog();
    }

    /**
     * Новый диалог начинается в начальном состоянии, без результатов поиска и с нулевыми счётчиками.
     */
    @Test
    void startsEmpty() {
        Assertions.assertEquals(DialogState.IDLE, dialog.state());
        Assertions.assertEquals(List.of(), dialog.found());
        Assertions.assertEquals(0, dialog.foundShown());
        Assertions.assertEquals(0, dialog.listShown());
        Assertions.assertEquals(0, dialog.rateNumber());
    }

    /**
     * Разрешённый переход меняет состояние, и по цепочке переходов можно пройти весь сценарий оценки.
     */
    @Test
    void allowedMoves() {
        dialog.moveTo(DialogState.RATE_NUMBER);
        Assertions.assertEquals(DialogState.RATE_NUMBER, dialog.state());

        dialog.moveTo(DialogState.RATE_VALUE);
        Assertions.assertEquals(DialogState.RATE_VALUE, dialog.state());

        dialog.moveTo(DialogState.IDLE);
        Assertions.assertEquals(DialogState.IDLE, dialog.state());
    }

    /**
     * Запрещённый переход вызывает {@link IllegalStateException} с понятным сообщением и не меняет
     * состояние.
     */
    @Test
    void forbiddenMove() {
        IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class,
                () -> dialog.moveTo(DialogState.RATE_VALUE));

        Assertions.assertEquals("Переход IDLE -> RATE_VALUE запрещён", exception.getMessage());
        Assertions.assertEquals(DialogState.IDLE, dialog.state());
    }

    /**
     * Новый поиск запоминает результаты и сбрасывает счётчик показанных; изменение исходного списка
     * потом не влияет на запомненные результаты.
     */
    @Test
    void startSearchRemembersCopy() {
        dialog.setFoundShown(3);
        List<Movie> results = new ArrayList<>(List.of(matrix, avatar));

        dialog.startSearch(results);
        results.clear();

        Assertions.assertEquals(List.of(matrix, avatar), dialog.found());
        Assertions.assertEquals(0, dialog.foundShown());
    }

    /**
     * Счётчики показанных результатов и записей списка и номер оцениваемого фильма хранятся
     * независимо друг от друга.
     */
    @Test
    void countersAreIndependent() {
        dialog.setFoundShown(3);
        dialog.setListShown(6);
        dialog.setRateNumber(2);

        Assertions.assertEquals(3, dialog.foundShown());
        Assertions.assertEquals(6, dialog.listShown());
        Assertions.assertEquals(2, dialog.rateNumber());
    }
}

