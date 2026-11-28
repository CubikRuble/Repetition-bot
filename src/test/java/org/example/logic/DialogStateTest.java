package org.example.logic;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Тесты таблицы состояний конечного автомата {@link DialogState}: какие состояния ждут ответа
 * пользователя и какие переходы между состояниями разрешены.
 */
class DialogStateTest {

    /** Состояния, в которых бот ничего не ждёт и принимает любую команду. */
    private final Set<DialogState> freeStates =
            EnumSet.of(DialogState.IDLE, DialogState.SEARCH_RESULTS, DialogState.LIST_PAGES);

    /** Для каждого состояния: в какие состояния из него разрешён переход. */
    private final Map<DialogState, Set<DialogState>> allowed = new EnumMap<>(DialogState.class);

    /**
     * Заполняет ожидаемую таблицу переходов. Она записана независимо от кода автомата, поэтому
     * тест сверяет код с описанием правил.
     */
    @BeforeEach
    void setUp() {
        Set<DialogState> anyButRateValue = EnumSet.complementOf(EnumSet.of(DialogState.RATE_VALUE));
        allowed.put(DialogState.IDLE, anyButRateValue);
        allowed.put(DialogState.SEARCH_RESULTS, anyButRateValue);
        allowed.put(DialogState.LIST_PAGES, anyButRateValue);
        allowed.put(DialogState.FIND_TITLE, EnumSet.of(DialogState.IDLE, DialogState.SEARCH_RESULTS));
        allowed.put(DialogState.REMOVE_TITLE, EnumSet.of(DialogState.IDLE));
        allowed.put(DialogState.SAVE_NUMBER, EnumSet.of(DialogState.IDLE, DialogState.SEARCH_RESULTS));
        allowed.put(DialogState.RATE_NUMBER, EnumSet.of(DialogState.IDLE, DialogState.RATE_VALUE));
        allowed.put(DialogState.RATE_VALUE, EnumSet.of(DialogState.IDLE));
    }

    /**
     * Ответа пользователя ждут ровно пять состояний диалога; три свободных состояния не ждут.
     */
    @Test
    void waitingStates() {
        for (DialogState state : DialogState.values()) {
            Assertions.assertEquals(!freeStates.contains(state), state.isWaitingForInput(), state.name());
        }
    }

    /**
     * Каждая пара состояний проверена: переход разрешён ровно тогда, когда он есть в таблице правил.
     */
    @Test
    void transitionTable() {
        for (DialogState from : DialogState.values()) {
            for (DialogState to : DialogState.values()) {
                Assertions.assertEquals(allowed.get(from).contains(to), from.canMoveTo(to),
                        from + " -> " + to);
            }
        }
    }

    /**
     * Из любого состояния можно вернуться в начальное: так работает /cancel.
     */
    @Test
    void everyStateReturnsToIdle() {
        for (DialogState state : DialogState.values()) {
            Assertions.assertTrue(state.canMoveTo(DialogState.IDLE), state.name());
        }
    }

    /**
     * К вводу оценки ведёт только выбор номера фильма: из остальных состояний перейти
     * в {@link DialogState#RATE_VALUE} нельзя.
     */
    @Test
    void rateValueOnlyAfterRateNumber() {
        for (DialogState state : DialogState.values()) {
            Assertions.assertEquals(state == DialogState.RATE_NUMBER, state.canMoveTo(DialogState.RATE_VALUE),
                    state.name());
        }
    }
}

