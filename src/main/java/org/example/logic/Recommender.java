package org.example.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import org.example.catalog.Movie;
import org.example.storage.WatchlistEntry;

/**
 * Подбор фильмов по похожим вкусам. Алгоритм для текущего пользователя A:
 * <ol>
 *   <li>Для каждого другого пользователя B находятся фильмы, которые оценили и A, и B.
 *       Если общих фильмов меньше {@link #MIN_COMMON_FILMS}, B пропускается.</li>
 *   <li>По общим фильмам считается средняя разница оценок d, а степень сходства
 *       S = 1 − d / {@link #MAX_RATING_DIFFERENCE}. Пользователь похож, если S ≥ {@link #MIN_SIMILARITY}.</li>
 *   <li>Кандидаты — фильмы, которые оценил хотя бы один похожий пользователь, а A ещё не оценил
 *       и не добавлял в свой список.</li>
 *   <li>Ожидаемая оценка кандидата E = (S₁·r₁ + … + Sₖ·rₖ) / (S₁ + … + Sₖ): среднее оценок
 *       похожих пользователей, в котором оценка более похожего пользователя весит больше.</li>
 *   <li>Остаются фильмы с E ≥ {@link #MIN_EXPECTED_RATING}; они сортируются по убыванию E
 *       (при равенстве — по названию), берутся не больше {@link #MAX_RESULTS} лучших.</li>
 * </ol>
 * Класс ничего не знает ни о хранилище, ни о Telegram: он получает готовые списки и возвращает список.
 */
public final class Recommender {
    /**
     * Наименьшее число общих оценённых фильмов, при котором сходство вообще считается.
     */
    static final int MIN_COMMON_FILMS = 2;

    /**
     * Наибольшая возможная разница двух оценок (10 и 1).
     */
    static final int MAX_RATING_DIFFERENCE = 9;

    /**
     * Наименьшая степень сходства, при которой пользователь считается похожим.
     */
    static final double MIN_SIMILARITY = 0.7;

    /**
     * Наименьшая ожидаемая оценка, при которой фильм рекомендуется.
     */
    static final double MIN_EXPECTED_RATING = 7.0;

    /**
     * Сколько рекомендаций возвращается не больше.
     */
    static final int MAX_RESULTS = 3;

    /**
     * Допуск при сравнении дробных чисел, чтобы ошибки округления не меняли результат.
     */
    private static final double EPSILON = 1e-9;

    /**
     * Подбирает рекомендации для пользователя.
     * @param mine все записи списка текущего пользователя: и оценённые, и нет
     * @param others оценённые фильмы остальных пользователей: идентификатор пользователя и его записи
     * @return не больше {@link #MAX_RESULTS} рекомендаций, лучшие первыми; пустой список, если советовать нечего
     */
    public List<Recommendation> recommend(List<WatchlistEntry> mine, Map<Long, List<WatchlistEntry>> others) {
        Map<Long, Integer> myRatings = ratingsByMovieId(mine);
        Set<Long> myMovieIds = new HashSet<>();
        for (WatchlistEntry entry : mine) {
            myMovieIds.add(entry.movie().id());
        }

        Map<Long, Movie> movies = new LinkedHashMap<>();
        Map<Long, Double> weightedRatings = new HashMap<>();
        Map<Long, Double> weights = new HashMap<>();
        for (List<WatchlistEntry> theirs : others.values()) {
            OptionalDouble similarity = similarity(myRatings, ratingsByMovieId(theirs));
            if (similarity.isEmpty() || similarity.getAsDouble() < MIN_SIMILARITY - EPSILON) {
                continue;
            }
            double weight = similarity.getAsDouble();
            for (WatchlistEntry entry : theirs) {
                long movieId = entry.movie().id();
                if (!entry.isWatched() || myMovieIds.contains(movieId)) {
                    continue;
                }
                movies.putIfAbsent(movieId, entry.movie());
                weightedRatings.merge(movieId, weight * entry.userRating(), Double::sum);
                weights.merge(movieId, weight, Double::sum);
            }
        }

        List<Recommendation> result = new ArrayList<>();
        for (Map.Entry<Long, Movie> candidate : movies.entrySet()) {
            long movieId = candidate.getKey();
            double expected = weightedRatings.get(movieId) / weights.get(movieId);
            if (expected >= MIN_EXPECTED_RATING - EPSILON) {
                result.add(new Recommendation(candidate.getValue(), expected));
            }
        }
        result.sort(Comparator.comparingDouble(Recommendation::expectedRating).reversed()
                .thenComparing(recommendation -> recommendation.movie().title()));
        return List.copyOf(result.subList(0, Math.min(MAX_RESULTS, result.size())));
    }

    /**
     * Считает степень сходства двух пользователей по их оценкам: S = 1 − d / 9, где d — средняя
     * разница оценок на общих фильмах. S = 1 означает полностью совпадающие оценки, S = 0 — на каждом
     * общем фильме одна оценка 1, а другая 10.
     * @param first оценки первого пользователя: идентификатор фильма и оценка
     * @param second оценки второго пользователя
     * @return сходство от 0 до 1 или пустое значение, если общих оценённых фильмов меньше двух
     */
    OptionalDouble similarity(Map<Long, Integer> first, Map<Long, Integer> second) {
        int commonCount = 0;
        int differenceSum = 0;
        for (Map.Entry<Long, Integer> mine : first.entrySet()) {
            Integer theirRating = second.get(mine.getKey());
            if (theirRating != null) {
                commonCount++;
                differenceSum += Math.abs(mine.getValue() - theirRating);
            }
        }
        if (commonCount < MIN_COMMON_FILMS) {
            return OptionalDouble.empty();
        }
        double averageDifference = (double) differenceSum / commonCount;
        return OptionalDouble.of(1.0 - averageDifference / MAX_RATING_DIFFERENCE);
    }

    /**
     * Собирает оценки пользователя в таблицу «идентификатор фильма — оценка». Фильмы без оценки
     * в таблицу не попадают, потому что мнения о них у пользователя нет.
     * @param entries записи списка пользователя
     * @return оценки пользователя
     */
    private Map<Long, Integer> ratingsByMovieId(List<WatchlistEntry> entries) {
        Map<Long, Integer> ratings = new HashMap<>();
        for (WatchlistEntry entry : entries) {
            if (entry.isWatched()) {
                ratings.put(entry.movie().id(), entry.userRating());
            }
        }
        return ratings;
    }
}
