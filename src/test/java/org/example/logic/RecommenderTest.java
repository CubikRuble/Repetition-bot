package org.example.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import org.example.catalog.Movie;
import org.example.storage.WatchlistEntry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Модульные тесты алгоритма рекомендаций {@link Recommender}. Тестам не нужны ни база данных,
 * ни Telegram: алгоритм получает готовые списки и возвращает список.
 */
class RecommenderTest {

    /** Допустимая погрешность при сравнении дробных чисел. */
    private static final double DELTA = 1e-9;

    /** Проверяемый алгоритм. */
    private final Recommender recommender = new Recommender();

    /**
     * Сходство: оценки совпадают, и тогда S = 1.
     */
    @Test
    void identicalRatings() {
        OptionalDouble similarity = recommender.similarity(ratings(9, 7), ratings(9, 7));

        Assertions.assertEquals(1.0, similarity.getAsDouble(), DELTA);
    }

    /**
     * Сходство: на каждом общем фильме оценки 1 и 10, и тогда S = 0.
     */
    @Test
    void oppositeRatings() {
        OptionalDouble similarity = recommender.similarity(ratings(1, 10), ratings(10, 1));

        Assertions.assertEquals(0.0, similarity.getAsDouble(), DELTA);
    }

    /**
     * Сходство считается по средней разнице: разницы 1 и 1 дают d = 1 и S = 1 − 1/9.
     */
    @Test
    void averageDifference() {
        OptionalDouble similarity = recommender.similarity(ratings(9, 7), ratings(8, 6));

        Assertions.assertEquals(1.0 - 1.0 / 9, similarity.getAsDouble(), DELTA);
    }

    /**
     * Разные разницы усредняются: разницы 6 и 5 дают d = 5,5.
     */
    @Test
    void differentDifferences() {
        OptionalDouble similarity = recommender.similarity(ratings(9, 7), ratings(3, 2));

        Assertions.assertEquals(1.0 - 5.5 / 9, similarity.getAsDouble(), DELTA);
    }

    /**
     * Сходство считается только по общим фильмам: лишние фильмы любого из пользователей не влияют.
     */
    @Test
    void nonCommonFilms() {
        Map<Long, Integer> first = ratings(9, 7);
        first.put(500L, 1);
        Map<Long, Integer> second = ratings(9, 7);
        second.put(600L, 10);

        Assertions.assertEquals(1.0, recommender.similarity(first, second).getAsDouble(), DELTA);
    }

    /**
     * Меньше двух общих фильмов: сходство не считается.
     */
    @Test
    void fewCommonFilms() {
        Assertions.assertTrue(recommender.similarity(ratings(9, 7), ratings(9)).isEmpty());
        Assertions.assertTrue(recommender.similarity(ratings(9, 7), new HashMap<>()).isEmpty());
        Assertions.assertTrue(recommender.similarity(new HashMap<>(), new HashMap<>()).isEmpty());
    }

    /**
     * Основной сценарий: один похожий пользователь оценил фильм на 10, он рекомендуется с оценкой 10.
     */
    @Test
    void similarUser() {
        List<WatchlistEntry> mine = entries(9, 7);
        Map<Long, List<WatchlistEntry>> others = others(withExtra(entries(9, 7), movie(100, "Интерстеллар"), 10));

        List<Recommendation> result = recommender.recommend(mine, others);

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals("Интерстеллар", result.get(0).movie().title());
        Assertions.assertEquals(10.0, result.get(0).expectedRating(), DELTA);
    }

    /**
     * Ожидаемая оценка — среднее, взвешенное по сходству; непохожий пользователь не учитывается.
     */
    @Test
    void weightedRating() {
        List<WatchlistEntry> mine = entries(9, 7);
        Movie interstellar = movie(100, "Интерстеллар");
        Movie inception = movie(101, "Начало");
        Movie shawshank = movie(102, "Побег из Шоушенка");
        Map<Long, List<WatchlistEntry>> others = others(
                withExtra(entries(9, 7), interstellar, 10),
                withExtra(withExtra(entries(8, 6), interstellar, 8), inception, 8),
                withExtra(entries(3, 2), shawshank, 10));

        List<Recommendation> result = recommender.recommend(mine, others);

        double secondSimilarity = 1.0 - 1.0 / 9;
        double expectedInterstellar = (1.0 * 10 + secondSimilarity * 8) / (1.0 + secondSimilarity);
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals("Интерстеллар", result.get(0).movie().title());
        Assertions.assertEquals(expectedInterstellar, result.get(0).expectedRating(), DELTA);
        Assertions.assertEquals("Начало", result.get(1).movie().title());
        Assertions.assertEquals(8.0, result.get(1).expectedRating(), DELTA);
    }

    /**
     * Граница похожести: S = 0,7 ещё считается похожим пользователем.
     */
    @Test
    void similarityAtLimit() {
        List<WatchlistEntry> mine = entries(5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        List<WatchlistEntry> theirs = entries(8, 8, 8, 8, 8, 8, 8, 8, 8, 5);

        List<Recommendation> result = recommender.recommend(mine,
                others(withExtra(theirs, movie(100, "Остров"), 9)));

        Assertions.assertEquals(1, result.size());
    }

    /**
     * Граница похожести: чуть ниже 0,7 пользователь уже не похож, и его оценки не используются.
     */
    @Test
    void similarityBelowLimit() {
        List<WatchlistEntry> mine = entries(5, 5, 5, 5, 5, 5, 5, 5, 5, 5);
        List<WatchlistEntry> theirs = entries(8, 8, 8, 8, 8, 8, 8, 8, 8, 6);

        List<Recommendation> result = recommender.recommend(mine,
                others(withExtra(theirs, movie(100, "Остров"), 9)));

        Assertions.assertTrue(result.isEmpty());
    }

    /**
     * Пользователь с одним общим фильмом пропускается, даже если оценки совпали.
     */
    @Test
    void oneCommonFilm() {
        List<WatchlistEntry> mine = entries(9, 7);
        List<WatchlistEntry> theirs = withExtra(entries(9), movie(100, "Остров"), 10);

        Assertions.assertTrue(recommender.recommend(mine, others(theirs)).isEmpty());
    }

    /**
     * Фильмы без оценки не считаются общими: мнения о них у пользователя нет.
     */
    @Test
    void unratedFilms() {
        List<WatchlistEntry> mine = entries(9, 0, 0);
        List<WatchlistEntry> theirs = withExtra(entries(9, 0, 0), movie(100, "Остров"), 10);

        Assertions.assertTrue(recommender.recommend(mine, others(theirs)).isEmpty());
    }

    /**
     * Фильм, который уже есть в списке пользователя (оценённый или нет), не рекомендуется.
     */
    @Test
    void filmsInMyList() {
        Movie rated = movie(100, "Оценённый");
        Movie unrated = movie(101, "Неоценённый");
        List<WatchlistEntry> mine = withExtra(withExtra(entries(9, 7), rated, 8), unrated, 0);
        List<WatchlistEntry> theirs = withExtra(withExtra(entries(9, 7), rated, 10), unrated, 10);

        Assertions.assertTrue(recommender.recommend(mine, others(theirs)).isEmpty());
    }

    /**
     * Неоценённые фильмы других пользователей не рекомендуются.
     */
    @Test
    void unratedOthers() {
        List<WatchlistEntry> theirs = withExtra(entries(9, 7), movie(100, "Остров"), 0);

        Assertions.assertTrue(recommender.recommend(entries(9, 7), others(theirs)).isEmpty());
    }

    /**
     * Фильм с ожидаемой оценкой ниже 7 не рекомендуется, а ровно 7 — рекомендуется.
     */
    @Test
    void ratingBelowSeven() {
        List<WatchlistEntry> theirs = withExtra(withExtra(entries(9, 7), movie(100, "Плохой"), 6),
                movie(101, "Граничный"), 7);

        List<Recommendation> result = recommender.recommend(entries(9, 7), others(theirs));

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals("Граничный", result.get(0).movie().title());
    }

    /**
     * Если все похожие пользователи оценили фильм на 7, ожидаемая оценка равна 7 и фильм рекомендуется,
     * хотя при делении дробных чисел в результате может получиться 6,999999999999999.
     */
    @Test
    void ratingSeven() {
        Movie island = movie(100, "Остров");
        Map<Long, List<WatchlistEntry>> others = others(
                withExtra(entries(9, 7), island, 7),
                withExtra(entries(6, 5), island, 7));

        List<Recommendation> result = recommender.recommend(entries(9, 7), others);

        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(7.0, result.get(0).expectedRating(), 1e-6);
    }

    /**
     * Рекомендации сортируются по убыванию ожидаемой оценки, при равенстве — по названию.
     */
    @Test
    void sorting() {
        List<WatchlistEntry> theirs = withExtra(withExtra(withExtra(entries(9, 7),
                movie(100, "Бета"), 8), movie(101, "Альфа"), 8), movie(102, "Гамма"), 9);

        List<Recommendation> result = recommender.recommend(entries(9, 7), others(theirs));

        Assertions.assertEquals(List.of("Гамма", "Альфа", "Бета"),
                result.stream().map(recommendation -> recommendation.movie().title()).toList());
    }

    /**
     * Возвращается не больше трёх лучших рекомендаций.
     */
    @Test
    void topThree() {
        List<WatchlistEntry> theirs = entries(9, 7);
        for (int i = 0; i < 5; i++) {
            theirs = withExtra(theirs, movie(100 + i, "Фильм " + i), 10 - i);
        }

        List<Recommendation> result = recommender.recommend(entries(9, 7), others(theirs));

        Assertions.assertEquals(3, result.size());
        Assertions.assertEquals(10.0, result.get(0).expectedRating(), DELTA);
        Assertions.assertEquals(8.0, result.get(2).expectedRating(), DELTA);
    }

    /**
     * Если других пользователей нет, советовать нечего.
     */
    @Test
    void noOtherUsers() {
        Assertions.assertTrue(recommender.recommend(entries(9, 7), new HashMap<>()).isEmpty());
    }

    /**
     * У пользователя нет оценок: общих фильмов нет ни с кем.
     */
    @Test
    void noMyRatings() {
        List<WatchlistEntry> theirs = withExtra(entries(9, 7), movie(100, "Остров"), 10);

        Assertions.assertTrue(recommender.recommend(new ArrayList<>(), others(theirs)).isEmpty());
    }

    /**
     * Создаёт таблицу оценок: фильмы получают идентификаторы 1, 2, … по порядку оценок.
     * @param values оценки подряд
     * @return оценки по идентификаторам фильмов
     */
    private Map<Long, Integer> ratings(int... values) {
        Map<Long, Integer> result = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            result.put((long) (i + 1), values[i]);
        }
        return result;
    }

    /**
     * Создаёт записи списка: фильмы получают идентификаторы 1, 2, … по порядку оценок; оценка 0
     * означает, что фильм не оценён.
     * @param values оценки подряд
     * @return записи списка
     */
    private List<WatchlistEntry> entries(int... values) {
        List<WatchlistEntry> result = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            result.add(new WatchlistEntry(movie(i + 1, "Общий фильм " + (i + 1)), values[i]));
        }
        return result;
    }

    /**
     * Возвращает копию списка с ещё одной записью.
     * @param entries исходный список
     * @param movie добавляемый фильм
     * @param rating оценка фильма, 0 — не оценён
     * @return новый список
     */
    private List<WatchlistEntry> withExtra(List<WatchlistEntry> entries, Movie movie, int rating) {
        List<WatchlistEntry> result = new ArrayList<>(entries);
        result.add(new WatchlistEntry(movie, rating));
        return result;
    }

    /**
     * Собирает таблицу «пользователь — его записи»; пользователи получают идентификаторы 2, 3, …
     * @param lists списки записей других пользователей
     * @return таблица для передачи в алгоритм
     */
    private Map<Long, List<WatchlistEntry>> others(List<WatchlistEntry>... lists) {
        Map<Long, List<WatchlistEntry>> result = new LinkedHashMap<>();
        for (int i = 0; i < lists.length; i++) {
            result.put((long) (i + 2), lists[i]);
        }
        return result;
    }

    /**
     * Создаёт фильм с заданными идентификатором и названием.
     * @param id идентификатор
     * @param title название
     * @return фильм
     */
    private Movie movie(long id, String title) {
        return new Movie(id, title, 2000, 7.0);
    }
}