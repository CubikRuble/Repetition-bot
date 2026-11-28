package org.example.logic;

import java.util.List;
import org.example.catalog.Movie;

/**
 * Диалог одного пользователя: текущее состояние автомата и данные, которые бот запоминает между
 * сообщениями (результаты последнего поиска, сколько из них и из списка уже показано, номер фильма,
 * который оценивают). Смена состояния проходит только через {@link #moveTo(DialogState)}, поэтому
 * запрещённый переход не может произойти незаметно.
 */
final class Dialog {

    /** Текущее состояние автомата. */
    private DialogState state = DialogState.IDLE;

    /** Результаты последнего успешного поиска. */
    private List<Movie> found = List.of();

    /** Сколько результатов последнего поиска уже показано. */
    private int foundShown;

    /** Сколько записей списка уже показано постранично. */
    private int listShown;

    /** Номер фильма в списке, которому бот сейчас спрашивает оценку. */
    private int rateNumber;

    /**
     * Возвращает текущее состояние.
     * @return состояние автомата
     */
    DialogState state() {
        return state;
    }

    /**
     * Переводит автомат в новое состояние.
     * @param next новое состояние
     * @throws IllegalStateException если переход из текущего состояния в новое запрещён
     */
    void moveTo(DialogState next) {
        if (!state.canMoveTo(next)) {
            throw new IllegalStateException("Переход " + state + " -> " + next + " запрещён");
        }
        state = next;
    }

    /**
     * Возвращает результаты последнего успешного поиска.
     * @return неизменяемый список; пустой, если поиска ещё не было или он ничего не нашёл
     */
    List<Movie> found() {
        return found;
    }

    /**
     * Возвращает только те результаты поиска, которые пользователь уже видел на показанных страницах.
     * Выбрать фильм можно только из них.
     * @return показанные результаты в порядке показа
     */
    List<Movie> shownFound() {
        return found.subList(0, foundShown);
    }

    /**
     * Запоминает результаты нового поиска и сбрасывает счётчик показанных.
     * @param results найденные фильмы
     */
    void startSearch(List<Movie> results) {
        found = List.copyOf(results);
        foundShown = 0;
    }

    /**
     * Возвращает, сколько результатов поиска уже показано.
     * @return число показанных результатов
     */
    int foundShown() {
        return foundShown;
    }

    /**
     * Запоминает, сколько результатов поиска показано.
     * @param count число показанных результатов
     */
    void setFoundShown(int count) {
        foundShown = count;
    }

    /**
     * Возвращает, сколько записей списка уже показано.
     * @return число показанных записей
     */
    int listShown() {
        return listShown;
    }

    /**
     * Запоминает, сколько записей списка показано.
     * @param count число показанных записей
     */
    void setListShown(int count) {
        listShown = count;
    }

    /**
     * Возвращает номер фильма, которому бот спрашивает оценку.
     * @return номер фильма в списке
     */
    int rateNumber() {
        return rateNumber;
    }

    /**
     * Запоминает номер фильма, которому бот будет спрашивать оценку.
     * @param number номер фильма в списке
     */
    void setRateNumber(int number) {
        rateNumber = number;
    }
}
