package org.example.logic;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.example.catalog.Movie;
import org.example.catalog.MovieCatalog;
import org.example.storage.WatchlistEntry;
import org.example.storage.WatchlistStorage;

/**
 * Логика диалога бота: список «посмотреть позже», поиск фильмов в каталоге, оценки просмотренных
 * фильмов, статистика, подбор фильма и рекомендации по похожим вкусам. Диалог устроен как конечный автомат:
 * у каждого пользователя есть состояние ({@link DialogState}), и от него зависит, как бот понимает очередное сообщение.
 * Через автомат проходят все команды. Команды {@code /find}, {@code /save}, {@code /remove}
 * и {@code /rate}, отправленные без аргументов, начинают пошаговый диалог, а {@code /cancel}
 * в любой момент возвращает бота в начальное состояние. Результаты поиска и список показываются
 * постранично, следующую страницу выводит {@code /more}. Класс не зависит от Telegram: принимает
 * идентификатор пользователя и текст сообщения (или действие кнопки) и возвращает {@link Reply}.
 */
public class BotLogic {

    /** Текст приветствия и справки по командам. */
    private static final String HELP_TEXT = "Привет! Я веду список фильмов «посмотреть позже».\n"
            + "Команды (если не указать аргумент, я спрошу его отдельно):\n"
            + "/find <название> — найти фильм на Кинопоиске\n"
            + "/more — показать следующие фильмы поиска или списка\n"
            + "/save <номер> — добавить в список фильм из последнего поиска\n"
            + "/list — показать список\n"
            + "/remove <название> — удалить фильм\n"
            + "/pick [после <год>] — посоветовать непросмотренный фильм из списка\n"
            + "/rate <номер> <оценка> — оценить фильм из списка (от 1 до 10) и отметить его просмотренным\n"
            + "/stats — показать число просмотренных фильмов и среднюю оценку\n"
            + "/recommend — посоветовать фильмы по оценкам пользователей с похожим вкусом\n"
            + "/cancel — отменить текущий диалог\n"
            + "/help — показать эту справку";

    /** Ответ на пустое сообщение. */
    private static final String EMPTY_MESSAGE_TEXT = "Вы отправили пустое сообщение.";

    /** Ответ на сообщение, которое не удалось понять. */
    private static final String UNKNOWN_TEXT = "Не понял вас. Список команд: /help";

    /** Ответ на /list и /rate, если список пуст. */
    private static final String EMPTY_LIST_TEXT = "Список пока пуст. Найдите фильм командой /find <название>";

    /** Ответ, если по запросу ничего не найдено. */
    private static final String NOTHING_FOUND_TEXT = "Ничего не найдено";

    /** Ответ, если Кинопоиск не отвечает. */
    private static final String CATALOG_UNAVAILABLE_TEXT = "Не удалось связаться с Кинопоиском. Попробуйте позже";

    /** Ответ при попытке сохранить фильм, который уже есть в списке. */
    private static final String ALREADY_IN_LIST_TEXT = "Этот фильм уже есть в списке";

    /** Ответ, если поиск ещё не выполнялся и сохранять нечего. */
    private static final String SEARCH_FIRST_TEXT = "Сначала найдите фильм: /find <название>";

    /** Ответ на /rate, если команда записана неверно. */
    private static final String RATE_FORMAT_TEXT = "Формат: /rate <номер> <оценка>";

    /** Ответ на /rate, если оценка не является целым числом от 1 до 10. */
    private static final String RATING_RANGE_TEXT = "Оценка должна быть целым числом от 1 до 10";

    /** Ответ на /stats, если пользователь ещё не оценил ни одного фильма. */
    private static final String NO_RATINGS_TEXT = "Вы пока ничего не оценили";

    /** Ответ на /recommend, если рекомендаций нет. */
    private static final String NO_RECOMMENDATIONS_TEXT =
            "Пока нет рекомендаций: оцените ещё несколько фильмов командой /rate <номер> <оценка>";

    /** Вопрос бота, когда он ждёт название фильма. */
    private static final String TITLE_PROMPT = "Введите название фильма";

    /** Вопрос бота, когда он ждёт номер фильма из результатов поиска. */
    private static final String SAVE_NUMBER_PROMPT = "Введите номер фильма из результатов поиска";

    /** Вопрос бота, когда он ждёт номер фильма из списка. */
    private static final String RATE_NUMBER_PROMPT = "Введите номер фильма из списка";

    /** Вопрос бота, когда он ждёт оценку. */
    private static final String RATE_VALUE_PROMPT = "Введите оценку от 1 до 10";

    /** Ответ в состоянии ожидания названия, если пользователь прислал что-то другое. */
    private static final String WAIT_TITLE_TEXT = "Нужно название фильма. Введите название или /cancel";

    /** Ответ в состоянии ожидания номера, если пользователь прислал что-то другое. */
    private static final String WAIT_NUMBER_TEXT = "Нужен номер фильма. Введите номер или /cancel";

    /** Ответ в состоянии ожидания оценки, если пользователь прислал что-то другое. */
    private static final String WAIT_RATING_TEXT = "Нужна оценка от 1 до 10. Введите оценку или /cancel";

    /** Ответ на /cancel, когда диалог отменён. */
    private static final String CANCELLED_TEXT = "Диалог отменён";

    /** Ответ на /cancel, когда отменять нечего. */
    private static final String NOTHING_TO_CANCEL_TEXT = "Отменять нечего";

    /** Приглашение показать следующие результаты поиска. */
    private static final String FIND_MORE_PROMPT = "Введите номер фильма или /more, чтобы показать ещё";

    /** Приглашение показать следующую страницу списка. */
    private static final String LIST_MORE_PROMPT = "Введите /more, чтобы показать ещё";

    /** Ответ на /more, когда все результаты уже показаны. */
    private static final String NO_MORE_TEXT = "Больше результатов нет";

    /** Ответ на /more, когда постраничного вывода нет. */
    private static final String NOTHING_TO_SHOW_TEXT =
            "Нечего показывать дальше. Сначала выполните /find <название> или /list";

    /** Ответ на нажатие кнопки, действие которой бот не знает. */
    private static final String UNKNOWN_BUTTON_TEXT = "Эта кнопка больше не работает";

    /** Ответ на нажатие кнопки фильма, которого нет в последних результатах поиска. */
    private static final String NOT_IN_LAST_RESULTS_TEXT = "Этого фильма нет в последних результатах поиска";

    /** Начало надписи на кнопке сохранения; после него идёт номер фильма в результатах. */
    private static final String SAVE_BUTTON_LABEL = "Добавить в список: ";

    /** Начало действия кнопки сохранения; после него идёт идентификатор фильма на Кинопоиске. */
    private static final String SAVE_ACTION_PREFIX = "save:";

    /** Сколько фильмов показывается на одной странице поиска и списка. */
    private final int pageSize = 3;

    /** Сколько фильмов запрашивается у каталога за один поиск (все страницы сразу). */
    private final int searchLimit = 9;

    /** Наименьшая допустимая оценка. */
    private final int minRating = 1;

    /** Наибольшая допустимая оценка. */
    private final int maxRating = 10;

    /** Хранилище, в котором лежат списки всех пользователей. */
    private final WatchlistStorage storage;

    /** Каталог, в котором ищутся фильмы. */
    private final MovieCatalog catalog;

    /** Подбор рекомендаций по похожим вкусам. */
    private final Recommender recommender = new Recommender();

    /** Диалоги пользователей: у каждого пользователя своё состояние автомата и свои данные. */
    private final Map<Long, Dialog> dialogs = new ConcurrentHashMap<>();

    /**
     * Создаёт логику бота, работающую с переданными хранилищем и каталогом.
     * @param storage хранилище списков пользователей
     * @param catalog каталог фильмов
     */
    public BotLogic(WatchlistStorage storage, MovieCatalog catalog) {
        this.storage = storage;
        this.catalog = catalog;
    }

    /**
     * Обрабатывает входящее сообщение с учётом текущего состояния пользователя и возвращает ответ.
     * Команды не чувствительны к регистру, суффикс вида {@code @имя_бота} игнорируется.
     * @param userId идентификатор пользователя, чей диалог обрабатывается
     * @param text текст сообщения, может быть {@code null}
     * @return ответ пользователю
     */
    public Reply handleMessage(long userId, String text) {
        if (text == null || text.isBlank()) {
            return new Reply(EMPTY_MESSAGE_TEXT);
        }
        Dialog dialog = dialogs.computeIfAbsent(userId, id -> new Dialog());
        String input = text.strip().replaceAll("\\s+", " ");
        String[] parts = input.split(" ", 2);
        String command = parts[0].split("@", 2)[0].toLowerCase(Locale.ROOT);
        String argument = parts.length > 1 ? parts[1] : "";

        if (command.equals("/cancel")) {
            return cancel(dialog);
        }
        if (dialog.state().isWaitingForInput()) {
            return continueDialog(userId, dialog, input);
        }
        if (dialog.state() == DialogState.SEARCH_RESULTS && parseNumber(input) != null) {
            return saveFound(userId, dialog, input);
        }
        return switch (command) {
            case "/start", "/help" -> new Reply(HELP_TEXT);
            case "/find" -> argument.isEmpty() ? ask(dialog, DialogState.FIND_TITLE, TITLE_PROMPT)
                    : searchAndShow(dialog, argument);
            case "/more" -> showMore(userId, dialog);
            case "/save" -> argument.isEmpty() ? startSave(dialog) : saveFound(userId, dialog, argument);
            case "/list" -> showList(userId, dialog);
            case "/remove" -> argument.isEmpty() ? ask(dialog, DialogState.REMOVE_TITLE, TITLE_PROMPT)
                    : new Reply(removeMovie(userId, argument));
            case "/pick" -> new Reply(pickMovie(userId, argument));
            case "/rate" -> argument.isEmpty() ? startRate(userId, dialog) : new Reply(rateMovie(userId, argument));
            case "/stats" -> new Reply(showStats(userId));
            case "/recommend" -> new Reply(recommend(userId));
            default -> new Reply(UNKNOWN_TEXT);
        };
    }

    /**
     * Обрабатывает нажатие кнопки под сообщением бота. Сейчас у бота одна кнопка: «Добавить в список»
     * под найденным фильмом. Пока бот ждёт ответ на свой вопрос, кнопки не работают, как и команды.
     * @param userId идентификатор пользователя, нажавшего кнопку
     * @param action строка-действие, которую логика сама положила в {@link Button}
     * @return ответ пользователю
     */
    public Reply handleButton(long userId, String action) {
        Dialog dialog = dialogs.computeIfAbsent(userId, id -> new Dialog());
        if (dialog.state().isWaitingForInput()) {
            return new Reply(waitingText(dialog.state()));
        }
        Long movieId = action != null && action.startsWith(SAVE_ACTION_PREFIX)
                ? parseId(action.substring(SAVE_ACTION_PREFIX.length())) : null;
        if (movieId == null) {
            return new Reply(UNKNOWN_BUTTON_TEXT);
        }
        for (Movie movie : dialog.shownFound()) {
            if (movie.id() == movieId) {
                return new Reply(saveMovie(userId, movie));
            }
        }
        return new Reply(dialog.found().isEmpty() ? SEARCH_FIRST_TEXT : NOT_IN_LAST_RESULTS_TEXT);
    }

    /**
     * Отменяет текущий диалог и возвращает бота в начальное состояние. Найденные фильмы при этом
     * не забываются: команда /save по-прежнему работает.
     * @param dialog диалог пользователя
     * @return ответ пользователю
     */
    private Reply cancel(Dialog dialog) {
        if (dialog.state() == DialogState.IDLE) {
            return new Reply(NOTHING_TO_CANCEL_TEXT);
        }
        dialog.moveTo(DialogState.IDLE);
        return new Reply(CANCELLED_TEXT);
    }

    /**
     * Переводит бота в состояние ожидания и задаёт пользователю вопрос.
     * @param dialog диалог пользователя
     * @param waiting состояние ожидания
     * @param prompt текст вопроса
     * @return ответ с вопросом
     */
    private Reply ask(Dialog dialog, DialogState waiting, String prompt) {
        dialog.moveTo(waiting);
        return new Reply(prompt);
    }

    /**
     * Обрабатывает ответ пользователя на вопрос бота в зависимости от состояния ожидания.
     * Доступен в пакете, чтобы тесты могли проверить защитную ветку для состояний без ожидания.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @param input сообщение пользователя без лишних пробелов
     * @return ответ пользователю
     */
    Reply continueDialog(long userId, Dialog dialog, String input) {
        return switch (dialog.state()) {
            case FIND_TITLE -> input.startsWith("/") ? new Reply(WAIT_TITLE_TEXT) : searchAndShow(dialog, input);
            case REMOVE_TITLE -> input.startsWith("/") ? new Reply(WAIT_TITLE_TEXT)
                    : finishRemove(userId, dialog, input);
            case SAVE_NUMBER -> continueSave(userId, dialog, input);
            case RATE_NUMBER -> continueRateNumber(userId, dialog, input);
            case RATE_VALUE -> continueRateValue(userId, dialog, input);
            case IDLE, SEARCH_RESULTS, LIST_PAGES ->
                    throw new IllegalStateException("Состояние не ожидает ответа: " + dialog.state());
        };
    }

    /**
     * Возвращает напоминание, чего бот ждёт в указанном состоянии ожидания.
     * @param state состояние ожидания
     * @return текст напоминания
     */
    String waitingText(DialogState state) {
        return switch (state) {
            case FIND_TITLE, REMOVE_TITLE -> WAIT_TITLE_TEXT;
            case SAVE_NUMBER, RATE_NUMBER -> WAIT_NUMBER_TEXT;
            case RATE_VALUE -> WAIT_RATING_TEXT;
            case IDLE, SEARCH_RESULTS, LIST_PAGES ->
                    throw new IllegalStateException("Состояние не ожидает ответа: " + state);
        };
    }

    /**
     * Удаляет фильм из списка пользователя по названию (без учёта регистра).
     * Если одноимённых фильмов несколько, удаляется первый из них.
     * @param userId идентификатор пользователя
     * @param title название фильма
     * @return текст ответа
     */
    private String removeMovie(long userId, String title) {
        for (WatchlistEntry entry : storage.getAll(userId)) {
            if (entry.movie().title().equalsIgnoreCase(title)) {
                storage.remove(userId, entry.movie().id());
                return "Фильм удалён";
            }
        }
        return "Такого фильма нет в списке";
    }

    /**
     * Завершает диалог удаления: удаляет фильм по названию и возвращает бота в начальное состояние.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @param title название фильма
     * @return ответ пользователю
     */
    private Reply finishRemove(long userId, Dialog dialog, String title) {
        dialog.moveTo(DialogState.IDLE);
        return new Reply(removeMovie(userId, title));
    }

    /**
     * Показывает первую страницу списка пользователя и запоминает, сколько записей показано.
     * У просмотренных фильмов после года показывается оценка пользователя.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @return страница списка или сообщение о том, что список пуст
     */
    private Reply showList(long userId, Dialog dialog) {
        if (storage.getAll(userId).isEmpty()) {
            dialog.moveTo(DialogState.IDLE);
            return new Reply(EMPTY_LIST_TEXT);
        }
        dialog.moveTo(DialogState.LIST_PAGES);
        dialog.setListShown(0);
        return showListPage(userId, dialog);
    }

    /**
     * Формирует следующую страницу списка, начиная с первой ещё не показанной записи. Нумерация
     * сквозная: у каждой записи номер, который она имеет в полном списке.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @return страница списка с приглашением показать ещё, если записи остались
     */
    private Reply showListPage(long userId, Dialog dialog) {
        List<WatchlistEntry> entries = storage.getAll(userId);
        int from = dialog.listShown();
        int to = Math.min(from + pageSize, entries.size());
        List<String> lines = new ArrayList<>();
        for (int i = from; i < to; i++) {
            WatchlistEntry entry = entries.get(i);
            String line = (i + 1) + ". " + entry.movie().title() + " (" + entry.movie().year() + ")";
            if (entry.isWatched()) {
                line += " — оценка " + entry.userRating();
            }
            lines.add(line);
        }
        dialog.setListShown(to);
        if (to < entries.size()) {
            lines.add(LIST_MORE_PROMPT);
        }
        return new Reply(String.join("\n", lines));
    }

    /**
     * Ищет фильмы в каталоге, запоминает результаты и показывает первую страницу. Если пользователь
     * отвечал на вопрос бота, диалог завершается, даже когда ничего не найдено.
     * @param dialog диалог пользователя
     * @param title название для поиска
     * @return первая страница результатов с кнопками или сообщение об ошибке
     */
    private Reply searchAndShow(Dialog dialog, String title) {
        List<Movie> found;
        try {
            found = catalog.search(title, searchLimit);
        } catch (IOException e) {
            if (dialog.state() == DialogState.FIND_TITLE) {
                dialog.moveTo(DialogState.IDLE);
            }
            return new Reply(CATALOG_UNAVAILABLE_TEXT);
        }
        dialog.startSearch(found);
        if (found.isEmpty()) {
            dialog.moveTo(DialogState.IDLE);
            return new Reply(NOTHING_FOUND_TEXT);
        }
        dialog.moveTo(DialogState.SEARCH_RESULTS);
        return showFoundPage(dialog);
    }

    /**
     * Формирует следующую страницу результатов поиска, начиная с первого ещё не показанного фильма.
     * Нумерация сквозная. К каждому показанному фильму прикрепляется кнопка «Добавить в список».
     * @param dialog диалог пользователя
     * @return страница результатов с приглашением показать ещё, если фильмы остались
     */
    private Reply showFoundPage(Dialog dialog) {
        List<Movie> found = dialog.found();
        int from = dialog.foundShown();
        int to = Math.min(from + pageSize, found.size());
        List<String> lines = new ArrayList<>();
        if (from == 0) {
            lines.add("Найдено:");
        }
        List<Button> buttons = new ArrayList<>();
        for (int i = from; i < to; i++) {
            lines.add((i + 1) + ". " + describe(found.get(i)));
            buttons.add(new Button(SAVE_BUTTON_LABEL + (i + 1), SAVE_ACTION_PREFIX + found.get(i).id()));
        }
        dialog.setFoundShown(to);
        if (to < found.size()) {
            lines.add(FIND_MORE_PROMPT);
        }
        return new Reply(String.join("\n", lines), buttons);
    }

    /**
     * Выполняет команду /more: показывает следующую страницу того, что пользователь листает сейчас
     * (результаты поиска или список).
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @return следующая страница или сообщение о том, что показывать больше нечего
     */
    Reply showMore(long userId, Dialog dialog) {
        return switch (dialog.state()) {
            case SEARCH_RESULTS -> dialog.foundShown() >= dialog.found().size()
                    ? new Reply(NO_MORE_TEXT) : showFoundPage(dialog);
            case LIST_PAGES -> dialog.listShown() >= storage.getAll(userId).size()
                    ? new Reply(NO_MORE_TEXT) : showListPage(userId, dialog);
            case IDLE -> new Reply(NOTHING_TO_SHOW_TEXT);
            case FIND_TITLE, REMOVE_TITLE, SAVE_NUMBER, RATE_NUMBER, RATE_VALUE ->
                    throw new IllegalStateException("Состояние ожидания обрабатывается раньше: " + dialog.state());
        };
    }

    /**
     * Начинает диалог сохранения: спрашивает номер фильма из результатов поиска.
     * @param dialog диалог пользователя
     * @return вопрос бота или подсказка, что сначала нужен поиск
     */
    private Reply startSave(Dialog dialog) {
        if (dialog.found().isEmpty()) {
            return new Reply(SEARCH_FIRST_TEXT);
        }
        return ask(dialog, DialogState.SAVE_NUMBER, SAVE_NUMBER_PROMPT);
    }

    /**
     * Добавляет в список пользователя один из фильмов, найденных последним поиском и уже показанных
     * на страницах результатов.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @param argument номер фильма в результатах поиска
     * @return ответ пользователю
     */
    private Reply saveFound(long userId, Dialog dialog, String argument) {
        Integer number = parseNumber(argument);
        if (number == null) {
            return new Reply("Укажите номер: /save <номер>");
        }
        if (dialog.found().isEmpty()) {
            return new Reply(SEARCH_FIRST_TEXT);
        }
        List<Movie> shown = dialog.shownFound();
        if (number < 1 || number > shown.size()) {
            return new Reply("В результатах поиска нет фильма с номером " + number);
        }
        return new Reply(saveMovie(userId, shown.get(number - 1)));
    }

    /**
     * Продолжает диалог сохранения: пользователь ответил на вопрос о номере фильма.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @param input ответ пользователя
     * @return ответ пользователю; при неверном номере бот остаётся в ожидании
     */
    private Reply continueSave(long userId, Dialog dialog, String input) {
        Integer number = parseNumber(input);
        if (number == null) {
            return new Reply(WAIT_NUMBER_TEXT);
        }
        List<Movie> shown = dialog.shownFound();
        if (number < 1 || number > shown.size()) {
            return new Reply("В результатах поиска нет фильма с номером " + number);
        }
        dialog.moveTo(DialogState.SEARCH_RESULTS);
        return new Reply(saveMovie(userId, shown.get(number - 1)));
    }

    /**
     * Сохраняет фильм в список пользователя без оценки.
     * @param userId идентификатор пользователя
     * @param movie фильм из результатов поиска
     * @return текст ответа
     */
    private String saveMovie(long userId, Movie movie) {
        if (!storage.add(userId, movie)) {
            return ALREADY_IN_LIST_TEXT;
        }
        return "Фильм «" + movie.title() + "» (" + movie.year() + ") добавлен в список";
    }

    /**
     * Начинает диалог оценки: спрашивает номер фильма из списка.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @return вопрос бота или сообщение о пустом списке
     */
    private Reply startRate(long userId, Dialog dialog) {
        if (storage.getAll(userId).isEmpty()) {
            return new Reply(EMPTY_LIST_TEXT);
        }
        return ask(dialog, DialogState.RATE_NUMBER, RATE_NUMBER_PROMPT);
    }

    /**
     * Продолжает диалог оценки: пользователь ответил на вопрос о номере фильма.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @param input ответ пользователя
     * @return следующий вопрос бота или сообщение об ошибке; при ошибке бот остаётся в ожидании
     */
    private Reply continueRateNumber(long userId, Dialog dialog, String input) {
        Integer number = parseNumber(input);
        if (number == null) {
            return new Reply(WAIT_NUMBER_TEXT);
        }
        if (number < 1 || number > storage.getAll(userId).size()) {
            return new Reply("В списке нет фильма с номером " + number);
        }
        dialog.setRateNumber(number);
        return ask(dialog, DialogState.RATE_VALUE, RATE_VALUE_PROMPT);
    }

    /**
     * Завершает диалог оценки: пользователь ответил на вопрос об оценке.
     * @param userId идентификатор пользователя
     * @param dialog диалог пользователя
     * @param input ответ пользователя
     * @return результат оценки; при неверной оценке бот остаётся в ожидании
     */
    private Reply continueRateValue(long userId, Dialog dialog, String input) {
        Integer rating = parseNumber(input);
        if (rating == null || rating < minRating || rating > maxRating) {
            return new Reply(WAIT_RATING_TEXT);
        }
        dialog.moveTo(DialogState.IDLE);
        return new Reply(applyRating(userId, dialog.rateNumber(), rating));
    }

    /**
     * Ставит оценку фильму из списка пользователя и тем самым отмечает его просмотренным.
     * Номер берётся из команды /list; повторная оценка заменяет прежнюю.
     * @param userId идентификатор пользователя
     * @param argument номер фильма и оценка через пробел; пустая строка, если их не указали
     * @return текст ответа
     */
    private String rateMovie(long userId, String argument) {
        String[] words = argument.split(" ");
        Integer number = words.length == 2 ? parseNumber(words[0]) : null;
        if (number == null) {
            return RATE_FORMAT_TEXT;
        }
        Integer rating = parseNumber(words[1]);
        if (rating == null || rating < minRating || rating > maxRating) {
            return RATING_RANGE_TEXT;
        }
        return applyRating(userId, number, rating);
    }

    /**
     * Сохраняет оценку фильму с указанным номером в списке пользователя.
     * @param userId идентификатор пользователя
     * @param number номер фильма в списке
     * @param rating оценка, уже проверенная на допустимость
     * @return текст ответа
     */
    private String applyRating(long userId, int number, int rating) {
        List<WatchlistEntry> entries = storage.getAll(userId);
        String notFoundText = "В списке нет фильма с номером " + number;
        if (number < 1 || number > entries.size()) {
            return notFoundText;
        }
        Movie movie = entries.get(number - 1).movie();
        if (!storage.rate(userId, movie.id(), rating)) {
            return notFoundText;
        }
        return "Фильм «" + movie.title() + "» отмечен как просмотренный, оценка " + rating;
    }

    /**
     * Считает просмотренные фильмы пользователя (те, у которых есть оценка) и их среднюю оценку.
     * @param userId идентификатор пользователя
     * @return число просмотренных фильмов и средняя оценка либо сообщение, что оценок нет
     */
    private String showStats(long userId) {
        int watchedCount = 0;
        int ratingSum = 0;
        for (WatchlistEntry entry : storage.getAll(userId)) {
            if (entry.isWatched()) {
                watchedCount++;
                ratingSum += entry.userRating();
            }
        }
        if (watchedCount == 0) {
            return NO_RATINGS_TEXT;
        }
        return String.format(Locale.ROOT, "Просмотрено фильмов: %d, средняя оценка: %.1f",
                watchedCount, (double) ratingSum / watchedCount);
    }

    /**
     * Советует непросмотренный фильм из списка пользователя с наивысшим рейтингом. Просмотренные
     * фильмы (с оценкой пользователя) пропускаются. Рейтинг и год берутся из сохранённых фильмов.
     * При равных рейтингах побеждает фильм, который стоит в списке раньше.
     * @param userId идентификатор пользователя
     * @param argument пустая строка или {@code после <год>}
     * @return текст ответа
     */
    private String pickMovie(long userId, String argument) {
        int minYear = 0;
        if (!argument.isEmpty()) {
            String[] words = argument.split(" ");
            Integer year = words.length == 2 && words[0].equalsIgnoreCase("после") ? parseNumber(words[1]) : null;
            if (year == null || year <= 0) {
                return "Формат: /pick [после <год>]";
            }
            minYear = year;
        }
        Movie best = null;
        for (WatchlistEntry entry : storage.getAll(userId)) {
            Movie movie = entry.movie();
            if (!entry.isWatched() && movie.year() >= minYear && (best == null || movie.rating() > best.rating())) {
                best = movie;
            }
        }
        return best == null ? "В вашем списке нет подходящих фильмов" : "Советую посмотреть: " + describe(best);
    }

    /**
     * Подбирает фильмы по оценкам пользователей с похожим вкусом (алгоритм описан в {@link Recommender}).
     * @param userId идентификатор пользователя
     * @return нумерованный список рекомендаций с ожидаемой оценкой или сообщение, что рекомендаций нет
     */
    private String recommend(long userId) {
        List<Recommendation> recommendations =
                recommender.recommend(storage.getAll(userId), storage.getRatedByOthers(userId));
        if (recommendations.isEmpty()) {
            return NO_RECOMMENDATIONS_TEXT;
        }
        List<String> lines = new ArrayList<>();
        lines.add("Рекомендую:");
        for (int i = 0; i < recommendations.size(); i++) {
            Recommendation recommendation = recommendations.get(i);
            lines.add(String.format(Locale.ROOT, "%d. %s (%d), ожидаемая оценка %.1f", i + 1,
                    recommendation.movie().title(), recommendation.movie().year(),
                    recommendation.expectedRating()));
        }
        return String.join("\n", lines);
    }

    /**
     * Описывает фильм одной строкой: название, год и рейтинг.
     * @param movie фильм
     * @return строка вида {@code Матрица (1999), рейтинг 8.5}
     */
    private String describe(Movie movie) {
        return String.format(Locale.ROOT, "%s (%d), рейтинг %.1f", movie.title(), movie.year(), movie.rating());
    }

    /**
     * Разбирает целое число из аргумента команды.
     * @param argument текст аргумента
     * @return число или {@code null}, если аргумент пуст или не является целым числом
     */
    private Integer parseNumber(String argument) {
        try {
            return Integer.parseInt(argument);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Разбирает идентификатор фильма из действия кнопки.
     * @param text текст идентификатора
     * @return идентификатор или {@code null}, если текст не является целым числом
     */
    private Long parseId(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
