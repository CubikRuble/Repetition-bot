package org.example.logic;

import org.example.catalog.Movie;

/**
 * Одна рекомендация: фильм и оценка, которую, по расчёту алгоритма, поставил бы ему пользователь.
 * @param movie рекомендуемый фильм
 * @param expectedRating ожидаемая оценка: среднее оценок похожих пользователей, взвешенное по сходству
 */
public record Recommendation(Movie movie, double expectedRating) {
}
