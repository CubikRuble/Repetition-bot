package org.example.logic;

/**
 * Состояния конечного автомата диалога. У каждого пользователя своё текущее состояние.
 * Свободные состояния принимают любую команду, а состояния ожидания ждут от пользователя
 * ответ на вопрос бота и пропускают только команду /cancel. Допустимые переходы между состояниями
 * описывает метод {@link #canMoveTo(DialogState)}: любой другой переход считается ошибкой.
 */
enum DialogState {

    /** Начальное состояние: бот ничего не ждёт. */
    IDLE,

    /** Бот показал результаты поиска: можно выбрать фильм номером или показать ещё командой /more. */
    SEARCH_RESULTS,

    /** Бот показывает список постранично: команда /more выводит следующую страницу списка. */
    LIST_PAGES,

    /** Бот спросил название фильма для поиска. */
    FIND_TITLE,

    /** Бот спросил название фильма для удаления из списка. */
    REMOVE_TITLE,

    /** Бот спросил номер фильма из результатов поиска, чтобы сохранить его. */
    SAVE_NUMBER,

    /** Бот спросил номер фильма из списка, чтобы оценить его. */
    RATE_NUMBER,

    /** Бот спросил оценку для уже выбранного фильма. */
    RATE_VALUE;

    /**
     * Показывает, что бот ждёт от пользователя ответ на свой вопрос и не принимает другие команды.
     * @return {@code true} для состояний ожидания, {@code false} для свободных состояний
     */
    boolean isWaitingForInput() {
        return switch (this) {
            case IDLE, SEARCH_RESULTS, LIST_PAGES -> false;
            case FIND_TITLE, REMOVE_TITLE, SAVE_NUMBER, RATE_NUMBER, RATE_VALUE -> true;
        };
    }

    /**
     * Проверяет, разрешён ли переход из этого состояния в указанное. Из свободных состояний можно
     * начать любой сценарий, кроме ввода оценки: к нему ведёт только выбор номера фильма. Из состояний
     * ожидания выходят либо по команде /cancel, либо после ответа пользователя.
     * @param next состояние, в которое хотят перейти
     * @return {@code true}, если переход разрешён
     */
    boolean canMoveTo(DialogState next) {
        return switch (this) {
            case IDLE, SEARCH_RESULTS, LIST_PAGES -> next != RATE_VALUE;
            case FIND_TITLE -> next == IDLE || next == SEARCH_RESULTS;
            case REMOVE_TITLE -> next == IDLE;
            case SAVE_NUMBER -> next == IDLE || next == SEARCH_RESULTS;
            case RATE_NUMBER -> next == IDLE || next == RATE_VALUE;
            case RATE_VALUE -> next == IDLE;
        };
    }
}
