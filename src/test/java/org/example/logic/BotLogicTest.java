package org.example.logic;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.example.catalog.Movie;
import org.example.catalog.MovieCatalog;
import org.example.storage.WatchlistEntry;
import org.example.storage.WatchlistStorage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Модульные тесты логики диалога {@link BotLogic}. Тесты не используют ни Telegram, ни интернет:
 * каталог и хранилище подменены.
 */
class BotLogicTest {

    /** Идентификатор первого пользователя в тестах. */
    private final long firstUserId = 1L;

    /** Идентификатор второго пользователя в тестах. */
    private final long secondUserId = 2L;

    /** Ожидаемый ответ на /list при пустом списке. */
    private static final String EMPTY_LIST = "Список пока пуст. Найдите фильм командой /find <название>";

    /** Ожидаемый текст справки по командам. */
    private static final String HELP = "Привет! Я веду список фильмов «посмотреть позже».\n"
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

    /** Ожидаемый ответ, если фильм уже есть в списке. */
    private static final String ALREADY_IN_LIST = "Этот фильм уже есть в списке";

    /** Ожидаемый ответ на /rate, записанную неверно. */
    private static final String RATE_FORMAT = "Формат: /rate <номер> <оценка>";

    /** Ожидаемый ответ на /rate с недопустимой оценкой. */
    private static final String RATING_RANGE = "Оценка должна быть целым числом от 1 до 10";

    /** Ожидаемый ответ на /stats, если оценок нет. */
    private static final String NO_RATINGS = "Вы пока ничего не оценили";

    /** Ожидаемый ответ на /recommend, если рекомендаций нет. */
    private static final String NO_RECOMMENDATIONS =
            "Пока нет рекомендаций: оцените ещё несколько фильмов командой /rate <номер> <оценка>";

    /** Ожидаемый ответ на /pick, если советовать нечего. */
    private static final String NOTHING_TO_PICK = "В вашем списке нет подходящих фильмов";

    /** Ожидаемый ответ после оценки «Матрицы» на 9. */
    private static final String MATRIX_RATED_9 = "Фильм «Матрица» отмечен как просмотренный, оценка 9";

    /** Ожидаемый ответ на /find «Матрица»: каталог знает четыре фильма, первая страница — три. */
    private static final String MATRIX_RESULTS = "Найдено:\n"
            + "1. Матрица (1999), рейтинг 8.5\n"
            + "2. Матрица: Перезагрузка (2003), рейтинг 7.2\n"
            + "3. Матрица: Революция (2003), рейтинг 6.8\n"
            + "Введите номер фильма или /more, чтобы показать ещё";

    /** Ожидаемая вторая страница поиска «Матрица»: нумерация продолжается, заголовка нет. */
    private static final String MATRIX_SECOND_PAGE = "4. Матрица: Воскрешение (2021), рейтинг 5.6";

    /** Ожидаемые тексты новых вопросов и ответов автомата. */
    private static final String TITLE_PROMPT = "Введите название фильма";

    /** Вопрос бота о номере фильма из результатов поиска. */
    private static final String SAVE_NUMBER_PROMPT = "Введите номер фильма из результатов поиска";

    /** Вопрос бота о номере фильма из списка. */
    private static final String RATE_NUMBER_PROMPT = "Введите номер фильма из списка";

    /** Вопрос бота об оценке. */
    private static final String RATE_VALUE_PROMPT = "Введите оценку от 1 до 10";

    /** Ответ бота, который ждёт название, на любую другую команду. */
    private static final String WAIT_TITLE = "Нужно название фильма. Введите название или /cancel";

    /** Ответ бота, который ждёт номер, на любую другую команду. */
    private static final String WAIT_NUMBER = "Нужен номер фильма. Введите номер или /cancel";

    /** Ответ бота, который ждёт оценку, на любую другую команду. */
    private static final String WAIT_RATING = "Нужна оценка от 1 до 10. Введите оценку или /cancel";

    /** Ответ на /cancel во время диалога. */
    private static final String CANCELLED = "Диалог отменён";

    /** Ответ на /cancel, когда отменять нечего. */
    private static final String NOTHING_TO_CANCEL = "Отменять нечего";

    /** Ответ на /more, когда все результаты уже показаны. */
    private static final String NO_MORE = "Больше результатов нет";

    /** Ответ на /more, когда ничего не листается. */
    private static final String NOTHING_TO_SHOW =
            "Нечего показывать дальше. Сначала выполните /find <название> или /list";

    /** Ответ на /save и кнопку, когда поиска ещё не было. */
    private static final String SEARCH_FIRST = "Сначала найдите фильм: /find <название>";

    /** Ответ на непонятное сообщение. */
    private static final String UNKNOWN = "Не понял вас. Список команд: /help";

    /** Ответ на нажатие кнопки с неизвестным действием. */
    private static final String UNKNOWN_BUTTON = "Эта кнопка больше не работает";

    /** Ответ на нажатие кнопки фильма, которого нет в последних результатах поиска. */
    private static final String NOT_IN_LAST_RESULTS = "Этого фильма нет в последних результатах поиска";

    /** Ожидаемый ответ на сохранение «Матрицы». */
    private static final String MATRIX_SAVED = "Фильм «Матрица» (1999) добавлен в список";

    /** Начало надписи кнопки «Добавить в список»; в конце стоит номер фильма в результатах. */
    private static final String SAVE_LABEL = "Добавить в список: ";

    /** Команды, которые во время диалога должны отклоняться. */
    private final String[] allCommands = {"/start", "/help", "/find Аватар", "/save 1", "/list",
            "/remove Матрица", "/pick", "/rate 1 5", "/stats", "/recommend", "/more"};

    /** Ожидаемый ответ на /find «Остров»: три разных фильма, два из них одного года. */
    private static final String ISLAND_RESULTS = "Найдено:\n"
            + "1. Остров (2005), рейтинг 7.5\n"
            + "2. Остров (2010), рейтинг 6.9\n"
            + "3. Остров (2005), рейтинг 8.1";

    /** Заготовленные ответы подменённого каталога: запрос в нижнем регистре и найденные фильмы. */
    private final Map<String, List<Movie>> catalogAnswers = new HashMap<>();

    /** Проверяемая логика; создаётся заново с пустым хранилищем перед каждым тестом. */
    private BotLogic logic;

    /**
     * Создаёт подменённый каталог без интернета и логику с пустым хранилищем перед каждым тестом.
     */
    @BeforeEach
    void setUp() {
        catalogAnswers.put("матрица", List.of(
                new Movie(1, "Матрица", 1999, 8.5),
                new Movie(2, "Матрица: Перезагрузка", 2003, 7.2),
                new Movie(3, "Матрица: Революция", 2003, 6.8),
                new Movie(4, "Матрица: Воскрешение", 2021, 5.6)));
        catalogAnswers.put("загадка", List.of(new Movie(30, "Загадка", 0, 9.0)));
        catalogAnswers.put("аватар", List.of(new Movie(5, "Аватар", 2009, 7.9)));
        catalogAnswers.put("интерстеллар", List.of(new Movie(9, "Интерстеллар", 2014, 8.6)));
        catalogAnswers.put("начало", List.of(new Movie(40, "Начало", 2010, 8.7)));
        catalogAnswers.put("побег", List.of(new Movie(41, "Побег из Шоушенка", 1994, 9.1)));
        catalogAnswers.put("остров", List.of(
                new Movie(10, "Остров", 2005, 7.5),
                new Movie(11, "Остров", 2010, 6.9),
                new Movie(12, "Остров", 2005, 8.1)));
        catalogAnswers.put("дубль", List.of(
                new Movie(20, "Дубль А", 2000, 7.0),
                new Movie(21, "Дубль Б", 2001, 7.0)));
        MovieCatalog catalog = (title, limit) -> {
            List<Movie> found = catalogAnswers.getOrDefault(title.toLowerCase(Locale.ROOT), List.of());
            return found.subList(0, Math.min(limit, found.size()));
        };
        logic = new BotLogic(new FakeStorage(), catalog);
    }

    /**
     * Рекомендации: сходство считается по оценкам, вклад пользователя зависит от сходства, непохожий
     * пользователь не учитывается (пример 3 из постановки задачи).
     */
    @Test
    void recommendByWeightedSimilarity() {
        rateAll(firstUserId, new String[] {"Матрица", "Аватар"}, new int[] {9, 7});
        rateAll(secondUserId, new String[] {"Матрица", "Аватар", "Интерстеллар"}, new int[] {9, 7, 10});
        rateAll(3L, new String[] {"Матрица", "Аватар", "Интерстеллар", "Начало"}, new int[] {8, 6, 8, 8});
        rateAll(4L, new String[] {"Матрица", "Аватар", "Побег"}, new int[] {3, 2, 10});

        Assertions.assertEquals("Рекомендую:\n"
                + "1. Интерстеллар (2014), ожидаемая оценка 9.1\n"
                + "2. Начало (2010), ожидаемая оценка 8.0", say(firstUserId, "/recommend"));
    }

    /**
     * Рекомендация с одним похожим пользователем: ожидаемая оценка равна его оценке (пример 1).
     */
    @Test
    void recommendFromSingleSimilarUser() {
        rateAll(firstUserId, new String[] {"Матрица", "Аватар"}, new int[] {9, 7});
        rateAll(secondUserId, new String[] {"Матрица", "Аватар", "Интерстеллар"}, new int[] {9, 7, 10});

        Assertions.assertEquals("Рекомендую:\n1. Интерстеллар (2014), ожидаемая оценка 10.0",
                say(firstUserId, "/recommend"));
    }

    /**
     * Рекомендаций нет: у пользователя нет оценок, и бот подсказывает, что делать (пример 2).
     */
    @Test
    void recommendWithoutRatings() {
        rateAll(secondUserId, new String[] {"Матрица", "Аватар", "Интерстеллар"}, new int[] {9, 7, 10});

        Assertions.assertEquals(NO_RECOMMENDATIONS, say(firstUserId, "/recommend"));
    }

    /**
     * Рекомендаций нет, если нет ни одного другого пользователя.
     */
    @Test
    void recommendWithoutOtherUsers() {
        rateAll(firstUserId, new String[] {"Матрица", "Аватар"}, new int[] {9, 7});

        Assertions.assertEquals(NO_RECOMMENDATIONS, say(firstUserId, "/recommend"));
    }

    /**
     * Фильм из собственного списка (даже неоценённый) не рекомендуется.
     */
    @Test
    void recommendSkipsFilmsFromOwnList() {
        rateAll(firstUserId, new String[] {"Матрица", "Аватар"}, new int[] {9, 7});
        saveFirstFound(firstUserId, "Интерстеллар");
        rateAll(secondUserId, new String[] {"Матрица", "Аватар", "Интерстеллар"}, new int[] {9, 7, 10});

        Assertions.assertEquals(NO_RECOMMENDATIONS, say(firstUserId, "/recommend"));
    }

    /**
     * Команда не чувствительна к регистру, понимает суффикс бота и не меняет состояние диалога:
     * после неё бот по-прежнему листает результаты поиска (после /save он остался в этом состоянии).
     */
    @Test
    void recommendKeepsDialogState() {
        rateAll(firstUserId, new String[] {"Матрица", "Аватар"}, new int[] {9, 7});
        rateAll(secondUserId, new String[] {"Матрица", "Аватар", "Интерстеллар"}, new int[] {9, 7, 10});

        Assertions.assertTrue(say(firstUserId, "/RECOMMEND@moviebot").startsWith("Рекомендую:"));
        Assertions.assertEquals(NO_MORE, say(firstUserId, "/more"));
    }

    /**
     * Удаление по названию без учёта регистра и лишних пробелов: фильм исчезает из списка.
     */
    @Test
    void removeByTitle() {
        saveFirstFound(firstUserId, "Матрица");

        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
        Assertions.assertEquals("Фильм удалён", say(firstUserId, "/remove   МАТРИЦА"));
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Ошибка удаления: такого фильма нет в списке; список не меняется.
     */
    @Test
    void removeErrors() {
        saveFirstFound(firstUserId, "Матрица");

        Assertions.assertEquals("Такого фильма нет в списке", say(firstUserId, "/remove Аватар"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * Список нумеруется с единицы и сохраняет порядок добавления; удаление не затрагивает остальные фильмы.
     */
    @Test
    void listOrder() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        saveFirstFound(firstUserId, "Интерстеллар");
        Assertions.assertEquals("1. Матрица (1999)\n2. Аватар (2009)\n3. Интерстеллар (2014)",
                say(firstUserId, "/list"));

        say(firstUserId, "/remove Аватар");
        Assertions.assertEquals("1. Матрица (1999)\n2. Интерстеллар (2014)", say(firstUserId, "/list"));
    }

    /**
     * Списки пользователей независимы: один и тот же фильм можно сохранить обоим.
     */
    @Test
    void separateLists() {
        saveFirstFound(firstUserId, "Матрица");
        Assertions.assertEquals(EMPTY_LIST, say(secondUserId, "/list"));

        saveFirstFound(secondUserId, "Матрица");
        say(firstUserId, "/remove Матрица");
        Assertions.assertEquals("1. Матрица (1999)", say(secondUserId, "/list"));
    }

    /**
     * Если Кинопоиск недоступен, /find отвечает понятным сообщением, а бот не падает.
     */
    @Test
    void catalogFailure() {
        MovieCatalog broken = (title, limit) -> {
            throw new IOException("нет связи");
        };
        BotLogic brokenLogic = new BotLogic(new FakeStorage(), broken);

        Assertions.assertEquals("Не удалось связаться с Кинопоиском. Попробуйте позже",
                brokenLogic.handleMessage(firstUserId, "/find Матрица").text());
        Assertions.assertEquals(EMPTY_LIST, brokenLogic.handleMessage(firstUserId, "/list").text());
    }

    /**
     * Команды не зависят от регистра и лишних пробелов, суффикс с именем бота игнорируется.
     */
    @Test
    void normalizedCommands() {
        Assertions.assertEquals(MATRIX_RESULTS, say(firstUserId, "  /FIND    матрица "));
        Assertions.assertEquals(MATRIX_SAVED,
                say(firstUserId, "/save@FirstReturnBot 1"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/List@FirstReturnBot"));
    }

    /**
     * /start и /help (в любом регистре и с пробелами) показывают полную справку по всем командам.
     */
    @Test
    void help() {
        for (String input : new String[] {"/start", "/help", " /HELP "}) {
            Assertions.assertEquals(HELP, say(firstUserId, input));
        }
    }

    /**
     * Пустое сообщение (null, пробелы, табуляция, перевод строки) получает отдельный ответ.
     */
    @Test
    void blankInput() {
        for (String input : new String[] {null, "", "   ", "\t", " \t\n "}) {
            Assertions.assertEquals("Вы отправили пустое сообщение.", say(firstUserId, input));
        }
    }

    /**
     * Неизвестный текст и удалённая команда /add получают подсказку про /help и не меняют список.
     */
    @Test
    void unknownInput() {
        for (String input : new String[] {"Матрица", "/unknown", "/add Матрица", "/", "find Матрица"}) {
            Assertions.assertEquals("Не понял вас. Список команд: /help", say(firstUserId, input));
        }
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Поиск, сохранение найденного фильма и просмотр списка (пример 1). Результаты идут по одному
     * фильму в строке, показываются не больше трёх, /save работает с последним поиском.
     */
    @Test
    void findAndSave() {
        Assertions.assertEquals(MATRIX_RESULTS, say(firstUserId, "/find Матрица"));
        Assertions.assertEquals("Фильм «Матрица» (1999) добавлен в список", say(firstUserId, "/save 1"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));

        say(firstUserId, "/find Аватар");
        Assertions.assertEquals("Фильм «Аватар» (2009) добавлен в список", say(firstUserId, "/save 1"));
    }

    /**
     * При пустой выдаче бот отвечает, что ничего не найдено, и не оставляет результатов для /save.
     */
    @Test
    void findErrors() {
        Assertions.assertEquals("Ничего не найдено", say(firstUserId, "/find Квантовый ляпсус"));
        Assertions.assertEquals(SEARCH_FIRST, say(firstUserId, "/save 1"));
    }

    /**
     * /save с номером без поиска (и после поиска, ничего не давшего) просит сначала найти фильм;
     * результаты поиска у каждого пользователя свои.
     */
    @Test
    void saveWithoutSearch() {
        String noSearch = SEARCH_FIRST;
        Assertions.assertEquals(noSearch, say(firstUserId, "/save 1"));

        say(firstUserId, "/find Квантовый ляпсус");
        Assertions.assertEquals(noSearch, say(firstUserId, "/save 1"));

        say(firstUserId, "/find Матрица");
        Assertions.assertEquals(noSearch, say(secondUserId, "/save 1"));
    }

    /**
     * Номер вне диапазона найденных фильмов не сохраняет ничего и называется в ответе.
     */
    @Test
    void saveOutOfRange() {
        say(firstUserId, "/find Матрица");

        for (String number : new String[] {"0", "4", "-1", "7"}) {
            Assertions.assertEquals("В результатах поиска нет фильма с номером " + number,
                    say(firstUserId, "/save " + number));
        }
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Номер, который не является целым числом, или лишние слова дают подсказку формата.
     */
    @Test
    void saveInvalidNumber() {
        say(firstUserId, "/find Матрица");

        for (String input : new String[] {"/save первый", "/save 1.5", "/save 1 2"}) {
            Assertions.assertEquals("Укажите номер: /save <номер>", say(firstUserId, input));
        }
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Сохраняется сам фильм с его идентификатором: одноимённые фильмы не путаются, а один и тот же
     * фильм повторно не добавляется.
     */
    @Test
    void sameTitleById() {
        Assertions.assertEquals(ISLAND_RESULTS, say(firstUserId, "/find Остров"));
        Assertions.assertEquals("Фильм «Остров» (2010) добавлен в список", say(firstUserId, "/save 2"));
        say(firstUserId, "/find Остров");
        Assertions.assertEquals("Фильм «Остров» (2005) добавлен в список", say(firstUserId, "/save 1"));
        Assertions.assertEquals(ALREADY_IN_LIST, say(firstUserId, "/save 1"));
        Assertions.assertEquals("1. Остров (2010)\n2. Остров (2005)", say(firstUserId, "/list"));

        Assertions.assertEquals("Фильм удалён", say(firstUserId, "/remove Остров"));
        Assertions.assertEquals("1. Остров (2005)", say(firstUserId, "/list"));
    }

    /**
     * Подбор фильма из списка (пример 2): лучший по рейтингу, с ограничением по году и без;
     * по сохранённым фильмам, а не по первому результату поиска.
     */
    @Test
    void pick() {
        Assertions.assertEquals("В вашем списке нет подходящих фильмов", say(firstUserId, "/pick"));

        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        Assertions.assertEquals("Советую посмотреть: Матрица (1999), рейтинг 8.5", say(firstUserId, "/pick"));
        Assertions.assertEquals("Советую посмотреть: Аватар (2009), рейтинг 7.9",
                say(firstUserId, "/pick ПОСЛЕ   2000"));

        saveFirstFound(firstUserId, "Интерстеллар");
        Assertions.assertEquals("Советую посмотреть: Интерстеллар (2014), рейтинг 8.6", say(firstUserId, "/pick"));
        Assertions.assertEquals("В вашем списке нет подходящих фильмов", say(firstUserId, "/pick после 2030"));

        say(secondUserId, "/find Остров");
        say(secondUserId, "/save 2");
        Assertions.assertEquals("Советую посмотреть: Остров (2010), рейтинг 6.9", say(secondUserId, "/pick"));
    }

    /**
     * При равных рейтингах /pick советует тот фильм, который стоит в списке раньше.
     */
    @Test
    void pickEqualRatings() {
        say(firstUserId, "/find Дубль");
        say(firstUserId, "/save 2");
        say(firstUserId, "/find Дубль");
        say(firstUserId, "/save 1");

        Assertions.assertEquals("1. Дубль Б (2001)\n2. Дубль А (2000)", say(firstUserId, "/list"));
        Assertions.assertEquals("Советую посмотреть: Дубль Б (2001), рейтинг 7.0",
                say(firstUserId, "/pick"));
    }

    /**
     * Неверная запись аргумента /pick даёт подсказку формата.
     */
    @Test
    void pickWrongFormat() {
        for (String input : new String[] {"/pick после", "/pick после abc", "/pick до 2000", "/pick 2000",
                "/pick после 0", "/pick после 2000 года"}) {
            Assertions.assertEquals("Формат: /pick [после <год>]", say(firstUserId, input));
        }
    }

    /**
     * Оценка отмечает фильм просмотренным (пример 1): ответ называет фильм и оценку, а /list
     * и /stats показывают её.
     */
    @Test
    void rateMarksWatched() {
        saveFirstFound(firstUserId, "Матрица");
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));

        Assertions.assertEquals(MATRIX_RATED_9, say(firstUserId, "/rate 1 9"));
        Assertions.assertEquals("1. Матрица (1999) — оценка 9", say(firstUserId, "/list"));
        Assertions.assertEquals("Просмотрено фильмов: 1, средняя оценка: 9.0",
                say(firstUserId, "/stats"));
    }

    /**
     * Повторная оценка заменяет прежнюю и не увеличивает число просмотренных фильмов;
     * команда понимает регистр, лишние пробелы и суффикс с именем бота.
     */
    @Test
    void rateReplaces() {
        saveFirstFound(firstUserId, "Матрица");

        Assertions.assertEquals("Фильм «Матрица» отмечен как просмотренный, оценка 7",
                say(firstUserId, "/Rate@FirstReturnBot  1   7"));
        Assertions.assertEquals(MATRIX_RATED_9, say(firstUserId, "/rate 1 9"));

        Assertions.assertEquals("1. Матрица (1999) — оценка 9", say(firstUserId, "/list"));
        Assertions.assertEquals("Просмотрено фильмов: 1, средняя оценка: 9.0",
                say(firstUserId, "/stats"));
    }

    /**
     * Номер в /rate берётся из /list: оценивается только выбранный фильм, остальные остаются
     * непросмотренными.
     */
    @Test
    void rateChosenOnly() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        saveFirstFound(firstUserId, "Интерстеллар");

        Assertions.assertEquals("Фильм «Аватар» отмечен как просмотренный, оценка 5",
                say(firstUserId, "/rate 2 5"));
        Assertions.assertEquals("1. Матрица (1999)\n2. Аватар (2009) — оценка 5\n3. Интерстеллар (2014)",
                say(firstUserId, "/list"));
    }

    /**
     * Крайние допустимые оценки 1 и 10 принимаются.
     */
    @Test
    void rateBoundaries() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");

        Assertions.assertEquals("Фильм «Матрица» отмечен как просмотренный, оценка 1",
                say(firstUserId, "/rate 1 1"));
        Assertions.assertEquals("Фильм «Аватар» отмечен как просмотренный, оценка 10",
                say(firstUserId, "/rate 2 10"));
        Assertions.assertEquals("Просмотрено фильмов: 2, средняя оценка: 5.5",
                say(firstUserId, "/stats"));
    }

    /**
     * /stats учитывает только оценённые фильмы и округляет среднюю оценку до десятых.
     */
    @Test
    void statsAverage() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        saveFirstFound(firstUserId, "Интерстеллар");

        say(firstUserId, "/rate 1 9");
        say(firstUserId, "/rate 2 6");
        Assertions.assertEquals("Просмотрено фильмов: 2, средняя оценка: 7.5",
                say(firstUserId, "/stats"));

        say(firstUserId, "/rate 3 8");
        Assertions.assertEquals("Просмотрено фильмов: 3, средняя оценка: 7.7",
                say(firstUserId, "/stats"));
    }

    /**
     * Без оценок /stats сообщает, что оценивать пока нечего: и при пустом списке, и когда
     * в списке есть только непросмотренные фильмы.
     */
    @Test
    void statsEmpty() {
        Assertions.assertEquals(NO_RATINGS, say(firstUserId, "/stats"));

        saveFirstFound(firstUserId, "Матрица");
        Assertions.assertEquals(NO_RATINGS, say(firstUserId, "/stats"));
    }

    /**
     * Удалённый оценённый фильм пропадает из статистики.
     */
    @Test
    void statsAfterRemove() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/rate 1 9");

        Assertions.assertEquals("Фильм удалён", say(firstUserId, "/remove Матрица"));
        Assertions.assertEquals(NO_RATINGS, say(firstUserId, "/stats"));
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Номер вне списка (в том числе у пустого списка) ничего не оценивает и называется в ответе.
     */
    @Test
    void rateUnknownNumber() {
        Assertions.assertEquals("В списке нет фильма с номером 1", say(secondUserId, "/rate 1 5"));

        saveFirstFound(firstUserId, "Матрица");
        for (String number : new String[] {"0", "2", "5", "-1"}) {
            Assertions.assertEquals("В списке нет фильма с номером " + number,
                    say(firstUserId, "/rate " + number + " 8"));
        }
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * Оценка вне диапазона от 1 до 10 или не целое число отклоняется, фильм остаётся непросмотренным.
     */
    @Test
    void rateInvalidRating() {
        saveFirstFound(firstUserId, "Матрица");

        for (String rating : new String[] {"0", "11", "-3", "7.5", "abc", "10x"}) {
            Assertions.assertEquals(RATING_RANGE, say(firstUserId, "/rate 1 " + rating));
        }
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
        Assertions.assertEquals(NO_RATINGS, say(firstUserId, "/stats"));
    }

    /**
     * Неверная запись /rate (нет оценки, номер не число, лишние слова) даёт
     * подсказку формата и ничего не меняет.
     */
    @Test
    void rateWrongFormat() {
        saveFirstFound(firstUserId, "Матрица");

        for (String input : new String[] {"/rate 1", "/rate abc 5", "/rate 1 2 3"}) {
            Assertions.assertEquals(RATE_FORMAT, say(firstUserId, input));
        }
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * /pick советует только непросмотренные фильмы (пример 2): оценённый фильм пропускается,
     * даже если у него лучший рейтинг, а когда непросмотренных не осталось, советовать нечего.
     */
    @Test
    void pickSkipsWatched() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        Assertions.assertEquals("Советую посмотреть: Матрица (1999), рейтинг 8.5",
                say(firstUserId, "/pick"));

        say(firstUserId, "/rate 1 9");
        Assertions.assertEquals("Советую посмотреть: Аватар (2009), рейтинг 7.9",
                say(firstUserId, "/pick"));
        Assertions.assertEquals(NOTHING_TO_PICK, say(firstUserId, "/pick после 2010"));

        say(firstUserId, "/rate 2 5");
        Assertions.assertEquals(NOTHING_TO_PICK, say(firstUserId, "/pick"));
    }

    /**
     * Оценки у пользователей свои: оценка одного не делает фильм просмотренным у другого.
     */
    @Test
    void ratingsPerUser() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(secondUserId, "Матрица");

        Assertions.assertEquals(MATRIX_RATED_9, say(firstUserId, "/rate 1 9"));

        Assertions.assertEquals("1. Матрица (1999)", say(secondUserId, "/list"));
        Assertions.assertEquals(NO_RATINGS, say(secondUserId, "/stats"));
        Assertions.assertEquals("Советую посмотреть: Матрица (1999), рейтинг 8.5",
                say(secondUserId, "/pick"));
        Assertions.assertEquals(NOTHING_TO_PICK, say(firstUserId, "/pick"));
    }

    /**
     * Пейджинг поиска (пример 1): /find показывает три фильма и подсказку, /more выводит следующие
     * с продолжением нумерации, а когда фильмы кончились, сообщает об этом. Фильм со второй страницы
     * выбирается своим номером.
     */
    @Test
    void findPaging() {
        Assertions.assertEquals(MATRIX_RESULTS, say(firstUserId, "/find Матрица"));
        Assertions.assertEquals(MATRIX_SECOND_PAGE, say(firstUserId, "/more"));
        Assertions.assertEquals(NO_MORE, say(firstUserId, "/more"));

        Assertions.assertEquals("Фильм «Матрица: Воскрешение» (2021) добавлен в список", say(firstUserId, "4"));
        Assertions.assertEquals("1. Матрица: Воскрешение (2021)", say(firstUserId, "/list"));
    }

    /**
     * Выбрать можно только показанный фильм: номер четвёртого фильма до /more не принимается,
     * а после показа второй страницы сохраняет фильм.
     */
    @Test
    void chooseOnlyShownMovies() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals("В результатах поиска нет фильма с номером 4", say(firstUserId, "4"));
        Assertions.assertEquals(SAVE_NUMBER_PROMPT, say(firstUserId, "/save"));
        Assertions.assertEquals("В результатах поиска нет фильма с номером 4", say(firstUserId, "4"));
        say(firstUserId, "/cancel");
        Assertions.assertEquals("В результатах поиска нет фильма с номером 4", say(firstUserId, "/save 4"));
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
        Assertions.assertEquals(NOT_IN_LAST_RESULTS, logic.handleButton(firstUserId, "save:4").text());

        say(firstUserId, "/find Матрица");
        say(firstUserId, "/more");
        Assertions.assertEquals("Фильм «Матрица: Воскрешение» (2021) добавлен в список", say(firstUserId, "4"));
    }

    /**
     * Выбрать можно фильм с любой показанной страницы: после /more по-прежнему доступен фильм
     * с первой.
     */
    @Test
    void chooseFromEarlierPage() {
        say(firstUserId, "/find Матрица");
        say(firstUserId, "/more");

        Assertions.assertEquals(MATRIX_SAVED, say(firstUserId, "1"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * Если все результаты поместились на одну страницу, подсказки про /more нет, а /more сообщает,
     * что больше ничего нет.
     */
    @Test
    void findSinglePage() {
        Assertions.assertEquals(ISLAND_RESULTS, say(firstUserId, "/find Остров"));
        Assertions.assertEquals(NO_MORE, say(firstUserId, "/more"));
    }

    /**
     * Новый поиск начинает пейджинг заново: /more снова показывает вторую страницу нового поиска.
     */
    @Test
    void newSearchRestartsPaging() {
        say(firstUserId, "/find Матрица");
        Assertions.assertEquals(MATRIX_SECOND_PAGE, say(firstUserId, "/more"));

        Assertions.assertEquals(MATRIX_RESULTS, say(firstUserId, "/find Матрица"));
        Assertions.assertEquals(MATRIX_SECOND_PAGE, say(firstUserId, "/more"));
    }

    /**
     * Выбор номера не выводит бота из режима выбора: неверный номер ничего не сохраняет, правильный
     * сохраняет фильм, а повторный выбор того же номера сообщает, что фильм уже в списке
     * (в списке остаётся один фильм).
     */
    @Test
    void numberChoiceKeepsSearch() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals("В результатах поиска нет фильма с номером 7", say(firstUserId, "7"));
        Assertions.assertEquals("Фильм «Матрица: Перезагрузка» (2003) добавлен в список", say(firstUserId, "2"));
        Assertions.assertEquals(ALREADY_IN_LIST, say(firstUserId, "2"));
        Assertions.assertEquals("1. Матрица: Перезагрузка (2003)", say(firstUserId, "/list"));
    }

    /**
     * Число вне режима выбора (до поиска, после пустой выдачи, после /cancel) бот не понимает,
     * а в режиме выбора то же число сохраняет фильм.
     */
    @Test
    void bareNumberOnlyInSearch() {
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));

        say(firstUserId, "/find Квантовый ляпсус");
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));

        say(firstUserId, "/find Матрица");
        say(firstUserId, "/cancel");
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));

        say(firstUserId, "/find Матрица");
        Assertions.assertEquals(MATRIX_SAVED, say(firstUserId, "1"));
    }

    /**
     * Пейджинг списка: /list показывает три записи и подсказку, /more выводит остальные
     * с продолжением нумерации, а потом сообщает, что больше нет.
     */
    @Test
    void listPaging() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        saveFirstFound(firstUserId, "Интерстеллар");
        saveFirstFound(firstUserId, "Остров");

        Assertions.assertEquals("1. Матрица (1999)\n2. Аватар (2009)\n3. Интерстеллар (2014)\n"
                + "Введите /more, чтобы показать ещё", say(firstUserId, "/list"));
        Assertions.assertEquals("4. Остров (2005)", say(firstUserId, "/more"));
        Assertions.assertEquals(NO_MORE, say(firstUserId, "/more"));
    }

    /**
     * На страницах списка у просмотренных фильмов видна оценка, а у непросмотренных её нет.
     */
    @Test
    void listPagesShowRatings() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        saveFirstFound(firstUserId, "Интерстеллар");
        saveFirstFound(firstUserId, "Остров");
        say(firstUserId, "/rate 2 7");
        say(firstUserId, "/rate 4 10");

        Assertions.assertEquals("1. Матрица (1999)\n2. Аватар (2009) — оценка 7\n3. Интерстеллар (2014)\n"
                + "Введите /more, чтобы показать ещё", say(firstUserId, "/list"));
        Assertions.assertEquals("4. Остров (2005) — оценка 10", say(firstUserId, "/more"));
    }

    /**
     * Короткий список помещается на одну страницу: подсказки нет, а /more сообщает, что больше нет.
     */
    @Test
    void shortListHasNoMore() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");

        Assertions.assertEquals("1. Матрица (1999)\n2. Аватар (2009)", say(firstUserId, "/list"));
        Assertions.assertEquals(NO_MORE, say(firstUserId, "/more"));
    }

    /**
     * Без поиска и списка листать нечего: /more сообщает об этом и после пустого списка,
     * и после пустой выдачи.
     */
    @Test
    void moreWithoutContext() {
        Assertions.assertEquals(NOTHING_TO_SHOW, say(firstUserId, "/more"));

        say(firstUserId, "/list");
        Assertions.assertEquals(NOTHING_TO_SHOW, say(firstUserId, "/more"));

        say(firstUserId, "/find Квантовый ляпсус");
        Assertions.assertEquals(NOTHING_TO_SHOW, say(firstUserId, "/more"));
    }

    /**
     * /more листает то, что пользователь смотрел последним: после /list это список, после /find
     * поиск. Другие команды, например /stats, листание не сбивают.
     */
    @Test
    void moreFollowsLastContext() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");
        saveFirstFound(firstUserId, "Интерстеллар");
        saveFirstFound(firstUserId, "Остров");
        say(firstUserId, "/find Матрица");

        say(firstUserId, "/list");
        say(firstUserId, "/stats");
        Assertions.assertEquals("4. Остров (2005)", say(firstUserId, "/more"));

        say(firstUserId, "/find Матрица");
        Assertions.assertEquals(MATRIX_SECOND_PAGE, say(firstUserId, "/more"));
    }

    /**
     * Диалог поиска: /find без названия спрашивает его, ответ-название выполняет поиск
     * (лишние пробелы не мешают), и после этого работает выбор номера.
     */
    @Test
    void findDialog() {
        Assertions.assertEquals(TITLE_PROMPT, say(firstUserId, "/find"));
        Assertions.assertEquals(MATRIX_RESULTS, say(firstUserId, "  МАТРИЦА  "));
        Assertions.assertEquals(MATRIX_SAVED, say(firstUserId, "1"));
    }

    /**
     * Диалог поиска завершается, даже если ничего не найдено или Кинопоиск не отвечает:
     * следующее сообщение уже обрабатывается как обычное.
     */
    @Test
    void findDialogEnds() {
        say(firstUserId, "/find");
        Assertions.assertEquals("Ничего не найдено", say(firstUserId, "Квантовый ляпсус"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "Матрица"));

        MovieCatalog broken = (title, limit) -> {
            throw new IOException("нет связи");
        };
        BotLogic brokenLogic = new BotLogic(new FakeStorage(), broken);
        brokenLogic.handleMessage(firstUserId, "/find");
        Assertions.assertEquals("Не удалось связаться с Кинопоиском. Попробуйте позже",
                brokenLogic.handleMessage(firstUserId, "Матрица").text());
        Assertions.assertEquals(UNKNOWN, brokenLogic.handleMessage(firstUserId, "Матрица").text());
    }

    /**
     * Диалог удаления: /remove без названия спрашивает его, фильм удаляется, а диалог заканчивается.
     * Неизвестный фильм тоже завершает диалог и ничего не удаляет.
     */
    @Test
    void removeDialog() {
        saveFirstFound(firstUserId, "Матрица");

        Assertions.assertEquals(TITLE_PROMPT, say(firstUserId, "/remove"));
        Assertions.assertEquals("Такого фильма нет в списке", say(firstUserId, "Аватар"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "Матрица"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));

        say(firstUserId, "/remove");
        Assertions.assertEquals("Фильм удалён", say(firstUserId, "МАТРИЦА"));
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Диалог сохранения: /save без номера спрашивает его, неверные ответы не сохраняют ничего
     * и оставляют бота в ожидании, верный номер сохраняет фильм.
     */
    @Test
    void saveDialog() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals(SAVE_NUMBER_PROMPT, say(firstUserId, "/save"));
        Assertions.assertEquals(WAIT_NUMBER, say(firstUserId, "привет"));
        Assertions.assertEquals("В результатах поиска нет фильма с номером 9", say(firstUserId, "9"));
        Assertions.assertEquals("Фильм «Матрица: Перезагрузка» (2003) добавлен в список", say(firstUserId, "2"));
        Assertions.assertEquals("1. Матрица: Перезагрузка (2003)", say(firstUserId, "/list"));
    }

    /**
     * Без поиска /save не начинает диалог: бот просит сначала найти фильм, и число после этого
     * не считается ответом.
     */
    @Test
    void saveDialogNeedsSearch() {
        Assertions.assertEquals(SEARCH_FIRST, say(firstUserId, "/save"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));
    }

    /**
     * Пошаговая оценка (пример 2): бот спрашивает номер и оценку, результат виден в /list
     * и /stats, а после оценки диалог закончен.
     */
    @Test
    void rateDialog() {
        saveFirstFound(firstUserId, "Матрица");

        Assertions.assertEquals(RATE_NUMBER_PROMPT, say(firstUserId, "/rate"));
        Assertions.assertEquals(RATE_VALUE_PROMPT, say(firstUserId, "1"));
        Assertions.assertEquals(MATRIX_RATED_9, say(firstUserId, "9"));

        Assertions.assertEquals("1. Матрица (1999) — оценка 9", say(firstUserId, "/list"));
        Assertions.assertEquals("Просмотрено фильмов: 1, средняя оценка: 9.0", say(firstUserId, "/stats"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "5"));
    }

    /**
     * Ошибки в пошаговой оценке не прерывают диалог: бот повторяет вопрос, пока не получит верный
     * номер и верную оценку, и ничего не оценивает раньше времени.
     */
    @Test
    void rateDialogErrors() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");

        say(firstUserId, "/rate");
        Assertions.assertEquals(WAIT_NUMBER, say(firstUserId, "abc"));
        Assertions.assertEquals("В списке нет фильма с номером 5", say(firstUserId, "5"));
        Assertions.assertEquals("В списке нет фильма с номером 0", say(firstUserId, "0"));
        Assertions.assertEquals(RATE_VALUE_PROMPT, say(firstUserId, "2"));

        for (String rating : new String[] {"abc", "0", "11", "7.5"}) {
            Assertions.assertEquals(WAIT_RATING, say(firstUserId, rating));
        }

        Assertions.assertEquals(CANCELLED, say(firstUserId, "/cancel"));
        Assertions.assertEquals(NO_RATINGS, say(firstUserId, "/stats"));
    }

    /**
     * Верная оценка после ошибок сохраняется у выбранного фильма, а не у другого.
     */
    @Test
    void rateDialogAfterErrors() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");

        say(firstUserId, "/rate");
        say(firstUserId, "2");
        say(firstUserId, "11");

        Assertions.assertEquals("Фильм «Аватар» отмечен как просмотренный, оценка 10", say(firstUserId, "10"));
        Assertions.assertEquals("1. Матрица (1999)\n2. Аватар (2009) — оценка 10", say(firstUserId, "/list"));
    }

    /**
     * Пошаговая оценка заменяет прежнюю оценку, поставленную командой с аргументами.
     */
    @Test
    void rateDialogReplacesRating() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/rate 1 9");

        say(firstUserId, "/rate");
        say(firstUserId, "1");
        say(firstUserId, "4");

        Assertions.assertEquals("1. Матрица (1999) — оценка 4", say(firstUserId, "/list"));
    }

    /**
     * С пустым списком оценивать нечего: /rate без аргументов не начинает диалог.
     */
    @Test
    void rateDialogNeedsList() {
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/rate"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));
    }

    /**
     * /cancel завершает любой диалог: после него бот снова в начальном состоянии (обычный текст
     * не принимается за ответ на вопрос), а команды работают.
     */
    @Test
    void cancelEveryDialog() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/find Матрица");
        String[][] dialogs = {{"/find"}, {"/remove"}, {"/save"}, {"/rate"}, {"/rate", "1"}};

        for (String[] steps : dialogs) {
            for (String step : steps) {
                say(firstUserId, step);
            }
            Assertions.assertEquals(CANCELLED, say(firstUserId, "/CANCEL@FirstReturnBot"));
            Assertions.assertEquals(UNKNOWN, say(firstUserId, "привет"));
            Assertions.assertEquals(HELP, say(firstUserId, "/help"));
        }
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
        Assertions.assertEquals(NO_RATINGS, say(firstUserId, "/stats"));
    }

    /**
     * Когда бот ничего не ждёт, отменять нечего; /cancel ничего не меняет в списке.
     */
    @Test
    void cancelWhenIdle() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/cancel");

        Assertions.assertEquals(NOTHING_TO_CANCEL, say(firstUserId, "/cancel"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * /cancel возвращает бота в начальное состояние, но найденные фильмы не забываются:
     * /save по-прежнему работает, а выбор голым номером и /more уже нет.
     */
    @Test
    void cancelKeepsFoundMovies() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals(CANCELLED, say(firstUserId, "/cancel"));
        Assertions.assertEquals(NOTHING_TO_SHOW, say(firstUserId, "/more"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));
        Assertions.assertEquals(MATRIX_SAVED, say(firstUserId, "/save 1"));
    }

    /**
     * Пока бот ждёт название для поиска, любая команда отклоняется, а ничего не ищется;
     * после ответа-названия диалог продолжается как обычно.
     */
    @Test
    void commandsRejectedWhileAskingFindTitle() {
        say(firstUserId, "/find");

        assertAllCommandsRejected(WAIT_TITLE);
        Assertions.assertEquals(MATRIX_RESULTS, say(firstUserId, "Матрица"));
    }

    /**
     * Пока бот ждёт название для удаления, любая команда отклоняется, а список не меняется.
     */
    @Test
    void commandsRejectedWhileAskingRemoveTitle() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/remove");

        assertAllCommandsRejected(WAIT_TITLE);
        Assertions.assertEquals("Фильм удалён", say(firstUserId, "Матрица"));
    }

    /**
     * Пока бот ждёт номер из результатов поиска, любая команда отклоняется, а ничего не сохраняется.
     */
    @Test
    void commandsRejectedWhileAskingSaveNumber() {
        say(firstUserId, "/find Матрица");
        say(firstUserId, "/save");

        assertAllCommandsRejected(WAIT_NUMBER);
        Assertions.assertEquals(CANCELLED, say(firstUserId, "/cancel"));
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Пока бот ждёт номер фильма для оценки, любая команда отклоняется, а оценка не ставится.
     */
    @Test
    void commandsRejectedWhileAskingRateNumber() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/rate");

        assertAllCommandsRejected(WAIT_NUMBER);
        Assertions.assertEquals(RATE_VALUE_PROMPT, say(firstUserId, "1"));
    }

    /**
     * Пока бот ждёт оценку, любая команда отклоняется, а оценка не ставится.
     */
    @Test
    void commandsRejectedWhileAskingRating() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/rate");
        say(firstUserId, "1");

        assertAllCommandsRejected(WAIT_RATING);
        Assertions.assertEquals(MATRIX_RATED_9, say(firstUserId, "9"));
        Assertions.assertEquals("1. Матрица (1999) — оценка 9", say(firstUserId, "/list"));
    }

    /**
     * Те же команды после /cancel работают: отказ был именно из-за диалога, а не из-за команд.
     */
    @Test
    void commandsWorkAfterCancel() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/rate");
        say(firstUserId, "/cancel");

        Assertions.assertEquals(HELP, say(firstUserId, "/help"));
        Assertions.assertEquals("1. Матрица (1999)", say(firstUserId, "/list"));
        Assertions.assertEquals(MATRIX_RATED_9, say(firstUserId, "/rate 1 9"));
    }

    /**
     * Состояние диалога у каждого пользователя своё: пока один отвечает на вопрос, второй
     * пользуется командами как обычно, а листание второго не влияет на первого.
     */
    @Test
    void dialogsPerUser() {
        saveFirstFound(firstUserId, "Матрица");
        say(firstUserId, "/rate");

        Assertions.assertEquals(WAIT_NUMBER, say(firstUserId, "/pick"));
        Assertions.assertEquals(NOTHING_TO_PICK, say(secondUserId, "/pick"));
        Assertions.assertEquals(HELP, say(secondUserId, "/help"));
        Assertions.assertEquals(RATE_VALUE_PROMPT, say(firstUserId, "1"));
    }

    /**
     * Листание у каждого пользователя своё: /more второго пользователя не продвигает поиск первого.
     */
    @Test
    void pagingPerUser() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals(NOTHING_TO_SHOW, say(secondUserId, "/more"));
        Assertions.assertEquals(MATRIX_SECOND_PAGE, say(firstUserId, "/more"));
    }

    /**
     * Под каждым найденным фильмом первой страницы есть кнопка «Добавить в список»: надпись
     * содержит номер фильма, а действие — его идентификатор в Кинопоиске. Кнопки второй страницы
     * относятся только к её фильмам.
     */
    @Test
    void buttonsUnderResults() {
        Reply first = logic.handleMessage(firstUserId, "/find Матрица");
        Assertions.assertEquals(List.of(new Button(SAVE_LABEL + "1", "save:1"),
                new Button(SAVE_LABEL + "2", "save:2"), new Button(SAVE_LABEL + "3", "save:3")), first.buttons());

        Reply second = logic.handleMessage(firstUserId, "/more");
        Assertions.assertEquals(MATRIX_SECOND_PAGE, second.text());
        Assertions.assertEquals(List.of(new Button(SAVE_LABEL + "4", "save:4")), second.buttons());
    }

    /**
     * Кнопки есть только у результатов поиска: остальные ответы кнопок не содержат.
     */
    @Test
    void noButtonsElsewhere() {
        saveFirstFound(firstUserId, "Матрица");

        for (String command : new String[] {"/start", "/list", "/pick", "/stats", "/more", "/cancel", "/find Квантовый ляпсус",
                "/save 5", "/rate", "/remove Аватар", "привет"}) {
            Assertions.assertEquals(List.of(), logic.handleMessage(firstUserId, command).buttons());
            say(firstUserId, "/cancel");
        }
    }

    /**
     * Нажатие кнопки работает как /save: фильм появляется в списке, а повторное нажатие сообщает,
     * что он уже там.
     */
    @Test
    void pressButton() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals("Фильм «Матрица: Перезагрузка» (2003) добавлен в список",
                logic.handleButton(firstUserId, "save:2").text());
        Assertions.assertEquals(ALREADY_IN_LIST, logic.handleButton(firstUserId, "save:2").text());
        Assertions.assertEquals("1. Матрица: Перезагрузка (2003)", say(firstUserId, "/list"));
    }

    /**
     * Кнопка фильма со второй страницы тоже работает, а нажатие не сбивает режим выбора: номер
     * после нажатия по-прежнему сохраняет фильм.
     */
    @Test
    void pressButtonKeepsSearch() {
        say(firstUserId, "/find Матрица");
        say(firstUserId, "/more");

        Assertions.assertEquals("Фильм «Матрица: Воскрешение» (2021) добавлен в список",
                logic.handleButton(firstUserId, "save:4").text());
        Assertions.assertEquals(MATRIX_SAVED, say(firstUserId, "1"));
        Assertions.assertEquals("1. Матрица: Воскрешение (2021)\n2. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * Кнопка из старого поиска не работает после нового поиска: фильма нет в последних результатах,
     * и в список ничего не попадает.
     */
    @Test
    void pressButtonFromOldSearch() {
        say(firstUserId, "/find Матрица");
        say(firstUserId, "/find Аватар");

        Assertions.assertEquals(NOT_IN_LAST_RESULTS, logic.handleButton(firstUserId, "save:2").text());
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
        Assertions.assertEquals("Фильм «Аватар» (2009) добавлен в список", logic.handleButton(firstUserId, "save:5").text());
    }

    /**
     * Без поиска кнопке нечего сохранять; результаты поиска у каждого пользователя свои.
     */
    @Test
    void pressButtonWithoutSearch() {
        Assertions.assertEquals(SEARCH_FIRST, logic.handleButton(firstUserId, "save:1").text());

        say(firstUserId, "/find Матрица");
        Assertions.assertEquals(SEARCH_FIRST, logic.handleButton(secondUserId, "save:1").text());
        Assertions.assertEquals(EMPTY_LIST, say(secondUserId, "/list"));
    }

    /**
     * Неизвестные и испорченные действия кнопок получают ответ «кнопка не работает»
     * и ничего не меняют.
     */
    @Test
    void pressUnknownButton() {
        say(firstUserId, "/find Матрица");

        for (String action : new String[] {"save:abc", "save:", "delete:1", "", null}) {
            Assertions.assertEquals(UNKNOWN_BUTTON, logic.handleButton(firstUserId, action).text());
        }
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Пока бот ждёт ответ на вопрос, кнопки не работают, как и команды: бот напоминает,
     * чего ждёт, и ничего не сохраняет.
     */
    @Test
    void pressButtonDuringDialog() {
        say(firstUserId, "/find Матрица");
        say(firstUserId, "/save");
        Assertions.assertEquals(WAIT_NUMBER, logic.handleButton(firstUserId, "save:1").text());

        say(firstUserId, "/cancel");
        say(firstUserId, "/find");
        Assertions.assertEquals(WAIT_TITLE, logic.handleButton(firstUserId, "save:1").text());

        say(firstUserId, "/cancel");
        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
    }

    /**
     * Проверяет, что каждая команда из {@link #allCommands} во время диалога получает один и тот же
     * ответ-напоминание. Так видно, что автомат отклоняет вообще все команды, а не только часть.
     * @param expected ожидаемый ответ-напоминание
     */
    private void assertAllCommandsRejected(String expected) {
        for (String command : allCommands) {
            Assertions.assertEquals(expected, say(firstUserId, command), command);
        }
    }

    /**
     * Бот просит у каталога девять фильмов за один поиск (три страницы) и передаёт название
     * без лишних пробелов.
     */
    @Test
    void searchAsksCatalogForNineMovies() {
        String[] requestedTitle = new String[1];
        int[] requestedLimit = new int[1];
        MovieCatalog recording = (title, limit) -> {
            requestedTitle[0] = title;
            requestedLimit[0] = limit;
            return List.of();
        };
        BotLogic recordingLogic = new BotLogic(new FakeStorage(), recording);

        recordingLogic.handleMessage(firstUserId, "/find   Матрица   Перезагрузка ");

        Assertions.assertEquals("Матрица Перезагрузка", requestedTitle[0]);
        Assertions.assertEquals(9, requestedLimit[0]);
    }

    /**
     * Границы номера в диалоге сохранения: 0, -1 и номер за последним показанным не принимаются
     * и оставляют бота в ожидании, а первый и последний показанные фильмы сохраняются.
     */
    @Test
    void saveDialogBounds() {
        say(firstUserId, "/find Матрица");
        say(firstUserId, "/save");

        for (String number : new String[] {"0", "-1", "4"}) {
            Assertions.assertEquals("В результатах поиска нет фильма с номером " + number, say(firstUserId, number));
        }
        Assertions.assertEquals("Фильм «Матрица: Революция» (2003) добавлен в список", say(firstUserId, "3"));

        say(firstUserId, "/save");
        Assertions.assertEquals(MATRIX_SAVED, say(firstUserId, "1"));
        Assertions.assertEquals("1. Матрица: Революция (2003)\n2. Матрица (1999)", say(firstUserId, "/list"));
    }

    /**
     * Границы оценки в пошаговом диалоге: 1 и 10 принимаются, 0 и 11 нет.
     */
    @Test
    void rateDialogBounds() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");

        say(firstUserId, "/rate");
        say(firstUserId, "1");
        Assertions.assertEquals(WAIT_RATING, say(firstUserId, "0"));
        Assertions.assertEquals(WAIT_RATING, say(firstUserId, "11"));
        Assertions.assertEquals("Фильм «Матрица» отмечен как просмотренный, оценка 1", say(firstUserId, "1"));

        say(firstUserId, "/rate");
        say(firstUserId, "2");
        Assertions.assertEquals("Фильм «Аватар» отмечен как просмотренный, оценка 10", say(firstUserId, "10"));
        Assertions.assertEquals("Просмотрено фильмов: 2, средняя оценка: 5.5", say(firstUserId, "/stats"));
    }

    /**
     * Границы номера фильма в диалоге оценки: первый и последний фильмы списка принимаются,
     * 0 и номер за последним нет.
     */
    @Test
    void rateDialogNumberBounds() {
        saveFirstFound(firstUserId, "Матрица");
        saveFirstFound(firstUserId, "Аватар");

        say(firstUserId, "/rate");
        Assertions.assertEquals("В списке нет фильма с номером 0", say(firstUserId, "0"));
        Assertions.assertEquals("В списке нет фильма с номером 3", say(firstUserId, "3"));
        Assertions.assertEquals(RATE_VALUE_PROMPT, say(firstUserId, "2"));
        say(firstUserId, "/cancel");

        say(firstUserId, "/rate");
        Assertions.assertEquals(RATE_VALUE_PROMPT, say(firstUserId, "1"));
    }

    /**
     * Год в /pick включается в выборку: «после 1999» оставляет фильм 1999 года, «после 2000» нет;
     * год 1 допустим, год 0 нет.
     */
    @Test
    void pickYearBounds() {
        saveFirstFound(firstUserId, "Матрица");

        Assertions.assertEquals("Советую посмотреть: Матрица (1999), рейтинг 8.5", say(firstUserId, "/pick после 1999"));
        Assertions.assertEquals("В вашем списке нет подходящих фильмов", say(firstUserId, "/pick после 2000"));
        Assertions.assertEquals("Советую посмотреть: Матрица (1999), рейтинг 8.5", say(firstUserId, "/pick после 1"));
        Assertions.assertEquals("Формат: /pick [после <год>]", say(firstUserId, "/pick после 0"));
    }

    /**
     * Фильм с неизвестным годом (0) попадает в обычный /pick, но не проходит ограничение по году.
     */
    @Test
    void pickUnknownYear() {
        saveFirstFound(firstUserId, "Загадка");

        Assertions.assertEquals("Советую посмотреть: Загадка (0), рейтинг 9.0", say(firstUserId, "/pick"));
        Assertions.assertEquals("В вашем списке нет подходящих фильмов", say(firstUserId, "/pick после 1"));
    }

    /**
     * Пустой список сбрасывает режим выбора: после /list с пустым списком число не сохраняет
     * найденный фильм, а /more нечего листать.
     */
    @Test
    void emptyListEndsSearchMode() {
        say(firstUserId, "/find Матрица");

        Assertions.assertEquals(EMPTY_LIST, say(firstUserId, "/list"));
        Assertions.assertEquals(UNKNOWN, say(firstUserId, "1"));
        Assertions.assertEquals(NOTHING_TO_SHOW, say(firstUserId, "/more"));
    }

    /**
     * Защитные проверки автомата: ответ пользователя нельзя обработать в состоянии без ожидания,
     * напоминание для такого состояния не существует, а /more в состоянии ожидания невозможна.
     */
    @Test
    void defensiveChecks() {
        BotLogic botLogic = new BotLogic(new FakeStorage(), (title, limit) -> List.of());
        Dialog dialog = new Dialog();

        IllegalStateException answer = Assertions.assertThrows(IllegalStateException.class,
                () -> botLogic.continueDialog(firstUserId, dialog, "текст"));
        Assertions.assertEquals("Состояние не ожидает ответа: IDLE", answer.getMessage());

        IllegalStateException reminder = Assertions.assertThrows(IllegalStateException.class,
                () -> botLogic.waitingText(DialogState.SEARCH_RESULTS));
        Assertions.assertEquals("Состояние не ожидает ответа: SEARCH_RESULTS", reminder.getMessage());

        dialog.moveTo(DialogState.FIND_TITLE);
        IllegalStateException more = Assertions.assertThrows(IllegalStateException.class,
                () -> botLogic.showMore(firstUserId, dialog));
        Assertions.assertEquals("Состояние ожидания обрабатывается раньше: FIND_TITLE", more.getMessage());
    }

    /**
     * Отправляет сообщение логике и возвращает только текст ответа.
     * @param userId идентификатор пользователя
     * @param text текст сообщения
     * @return текст ответа бота
     */
    private String say(long userId, String text) {
        return logic.handleMessage(userId, text).text();
    }

    /**
     * Добавляет пользователю фильмы и оценивает их, как это делают команды /find, /save и /rate.
     * Номер в списке равен порядку фильма в массиве.
     * @param userId идентификатор пользователя
     * @param titles названия фильмов для поиска
     * @param ratings оценки фильмов в том же порядке
     */
    private void rateAll(long userId, String[] titles, int[] ratings) {
        for (int i = 0; i < titles.length; i++) {
            saveFirstFound(userId, titles[i]);
            say(userId, "/rate " + (i + 1) + " " + ratings[i]);
        }
    }

    /**
     * Ищет фильм и сохраняет первый из найденных, как это делает пользователь командами /find и /save.
     * @param userId идентификатор пользователя
     * @param title название для поиска
     */
    private void saveFirstFound(long userId, String title) {
        say(userId, "/find " + title);
        say(userId, "/save 1");
    }

    /**
     * Хранилище в памяти для тестов логики: логике не нужна настоящая база данных.
     */
    private class FakeStorage implements WatchlistStorage {

        /** Записи списков по идентификаторам пользователей. */
        private final Map<Long, List<WatchlistEntry>> lists = new HashMap<>();

        /**
         * Возвращает копию списка пользователя.
         * @param userId идентификатор пользователя
         * @return записи в порядке добавления
         */
        @Override
        public List<WatchlistEntry> getAll(long userId) {
            return List.copyOf(lists.getOrDefault(userId, List.of()));
        }

        /**
         * Добавляет фильм без оценки, если фильма с таким идентификатором у пользователя нет.
         * @param userId идентификатор пользователя
         * @param movie фильм
         * @return {@code true}, если фильм добавлен
         */
        @Override
        public boolean add(long userId, Movie movie) {
            List<WatchlistEntry> entries = lists.computeIfAbsent(userId, id -> new ArrayList<>());
            boolean exists = entries.stream().anyMatch(saved -> saved.movie().id() == movie.id());
            return !exists && entries.add(new WatchlistEntry(movie, WatchlistEntry.NOT_RATED));
        }

        /**
         * Заменяет оценку фильма пользователя.
         * @param userId идентификатор пользователя
         * @param movieId идентификатор фильма
         * @param rating новая оценка
         * @return {@code true}, если фильм был в списке
         */
        @Override
        public boolean rate(long userId, long movieId, int rating) {
            List<WatchlistEntry> entries = lists.getOrDefault(userId, new ArrayList<>());
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).movie().id() == movieId) {
                    entries.set(i, new WatchlistEntry(entries.get(i).movie(), rating));
                    return true;
                }
            }
            return false;
        }

        /**
         * Возвращает оценённые фильмы всех пользователей, кроме указанного.
         * @param userId идентификатор пользователя, чьи записи исключаются
         * @return оценённые записи по идентификаторам других пользователей
         */
        @Override
        public Map<Long, List<WatchlistEntry>> getRatedByOthers(long userId) {
            Map<Long, List<WatchlistEntry>> result = new HashMap<>();
            for (Map.Entry<Long, List<WatchlistEntry>> saved : lists.entrySet()) {
                if (saved.getKey() != userId) {
                    result.put(saved.getKey(), saved.getValue().stream().filter(WatchlistEntry::isWatched).toList());
                }
            }
            return result;
        }

        /**
         * Удаляет фильм с указанным идентификатором.
         * @param userId идентификатор пользователя
         * @param movieId идентификатор фильма
         * @return {@code true}, если фильм был удалён
         */
        @Override
        public boolean remove(long userId, long movieId) {
            return lists.getOrDefault(userId, new ArrayList<>())
                    .removeIf(entry -> entry.movie().id() == movieId);
        }
    }
}
