package org.example.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.example.catalog.Movie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Тесты хранилища {@link JdbcWatchlistStorage} на настоящем сервере PostgreSQL. Сервер поднимается
 * Testcontainers в Docker один раз на весь класс, а перед каждым тестом таблица очищается, поэтому
 * тесты не зависят друг от друга. Если Docker не запущен, тесты этого класса пропускаются.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class JdbcWatchlistStorageTest {

    /** Идентификатор первого пользователя в тестах. */
    private final long firstUserId = 1L;

    /** Идентификатор второго пользователя в тестах. */
    private final long secondUserId = 2L;

    /** Контейнер с PostgreSQL; запускается один раз перед всеми тестами класса. */
    private PostgreSQLContainer<?> postgres;

    /** Проверяемое хранилище; создаётся заново перед каждым тестом. */
    private JdbcWatchlistStorage storage;

    /**
     * Запускает контейнер с PostgreSQL. Если Docker недоступен, все тесты класса пропускаются.
     */
    @BeforeAll
    void startDatabase() {
        Assumptions.assumeTrue(DockerClientFactory.instance().isDockerAvailable(),
                "Docker не запущен: тесты хранилища пропущены");
        postgres = new PostgreSQLContainer<>("postgres:16");
        postgres.start();
    }

    /**
     * Останавливает контейнер после всех тестов класса.
     */
    @AfterAll
    void stopDatabase() {
        if (postgres != null) {
            postgres.stop();
        }
    }

    /**
     * Создаёт хранилище и очищает таблицу, чтобы каждый тест начинался с пустой базы.
     * @throws SQLException если очистить таблицу не удалось
     */
    @BeforeEach
    void setUp() throws SQLException {
        storage = newStorage();
        try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(),
                postgres.getUsername(), postgres.getPassword());
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("TRUNCATE TABLE watchlist_movies");
        }
    }

    /** Фильм «Матрица» для тестов. */
    private final Movie matrix = new Movie(301, "Матрица", 1999, 8.5);

    /** Фильм «Аватар» для тестов. */
    private final Movie avatar = new Movie(251733, "Аватар", 2009, 7.9);

    /** Фильм «Дюна» 2021 года для тестов. */
    private final Movie dune = new Movie(409424, "Дюна", 2021, 7.8);

    /**
     * У пользователя, которого хранилище не знает, список пустой.
     */
    @Test
    void emptyForUnknownUser() {
        Assertions.assertEquals(List.of(), storage.getAll(firstUserId));
    }

    /**
     * Фильм возвращается целиком: идентификатор, название, год и рейтинг сохраняются без потерь.
     */
    @Test
    void storesAllFields() {
        Assertions.assertTrue(storage.add(firstUserId, matrix));

        Assertions.assertEquals(unrated(matrix), storage.getAll(firstUserId));
    }

    /**
     * Фильмы возвращаются в том порядке, в котором их добавили.
     */
    @Test
    void keepsInsertionOrder() {
        storage.add(firstUserId, matrix);
        storage.add(firstUserId, avatar);
        storage.add(firstUserId, dune);

        Assertions.assertEquals(unrated(matrix, avatar, dune), storage.getAll(firstUserId));
    }

    /**
     * Один и тот же фильм нельзя добавить пользователю дважды.
     */
    @Test
    void noDuplicates() {
        Assertions.assertTrue(storage.add(firstUserId, matrix));
        Assertions.assertFalse(storage.add(firstUserId, matrix));

        Assertions.assertEquals(unrated(matrix), storage.getAll(firstUserId));
    }

    /**
     * Одноимённые фильмы с разными идентификаторами считаются разными фильмами.
     */
    @Test
    void sameTitleDifferentIds() {
        Movie islandOld = new Movie(10, "Остров", 2005, 7.5);
        Movie islandNew = new Movie(11, "Остров", 2010, 6.9);

        Assertions.assertTrue(storage.add(firstUserId, islandOld));
        Assertions.assertTrue(storage.add(firstUserId, islandNew));

        Assertions.assertEquals(unrated(islandOld, islandNew), storage.getAll(firstUserId));
    }

    /**
     * Списки разных пользователей не пересекаются, а один фильм может быть у обоих.
     */
    @Test
    void usersAreIndependent() {
        storage.add(firstUserId, matrix);
        storage.add(secondUserId, avatar);
        Assertions.assertTrue(storage.add(secondUserId, matrix));

        Assertions.assertEquals(unrated(matrix), storage.getAll(firstUserId));
        Assertions.assertEquals(unrated(avatar, matrix), storage.getAll(secondUserId));
    }

    /**
     * Возвращённый список нельзя изменить, а последующие добавления в него не попадают.
     */
    @Test
    void returnsImmutableSnapshot() {
        storage.add(firstUserId, matrix);
        List<WatchlistEntry> snapshot = storage.getAll(firstUserId);

        WatchlistEntry extra = new WatchlistEntry(avatar, WatchlistEntry.NOT_RATED);

        Assertions.assertThrows(UnsupportedOperationException.class, () -> snapshot.add(extra));

        storage.add(firstUserId, avatar);
        Assertions.assertEquals(unrated(matrix), snapshot);
    }

    /**
     * Существующий фильм удаляется по идентификатору, остальные остаются на своих местах.
     */
    @Test
    void removeExisting() {
        storage.add(firstUserId, matrix);
        storage.add(firstUserId, avatar);
        storage.add(firstUserId, dune);

        Assertions.assertTrue(storage.remove(firstUserId, avatar.id()));
        Assertions.assertEquals(unrated(matrix, dune), storage.getAll(firstUserId));
    }

    /**
     * Удалённый фильм можно добавить снова, он встаёт в конец списка.
     */
    @Test
    void readdAfterRemove() {
        storage.add(firstUserId, matrix);
        storage.add(firstUserId, avatar);
        storage.remove(firstUserId, matrix.id());

        Assertions.assertTrue(storage.add(firstUserId, matrix));
        Assertions.assertEquals(unrated(avatar, matrix), storage.getAll(firstUserId));
    }

    /**
     * Удаление несуществующего фильма ничего не меняет.
     */
    @Test
    void removeMissing() {
        storage.add(firstUserId, matrix);

        Assertions.assertFalse(storage.remove(firstUserId, avatar.id()));
        Assertions.assertEquals(unrated(matrix), storage.getAll(firstUserId));
    }

    /**
     * Удаление у неизвестного пользователя не вызывает ошибок.
     */
    @Test
    void removeUnknownUser() {
        Assertions.assertFalse(storage.remove(firstUserId, matrix.id()));
    }

    /**
     * Удаление у одного пользователя не затрагивает тот же фильм у другого.
     */
    @Test
    void removeKeepsOtherUsers() {
        storage.add(firstUserId, matrix);
        storage.add(secondUserId, matrix);

        Assertions.assertTrue(storage.remove(firstUserId, matrix.id()));
        Assertions.assertEquals(List.of(), storage.getAll(firstUserId));
        Assertions.assertEquals(unrated(matrix), storage.getAll(secondUserId));
    }

    /**
     * Очень большие идентификаторы пользователей и фильмов хранятся без потерь.
     */
    @Test
    void largeIds() {
        long bigUserId = 5_000_000_000L;
        Movie bigMovie = new Movie(6_000_000_000L, "Матрица", 1999, 8.5);
        storage.add(bigUserId, bigMovie);

        Assertions.assertEquals(unrated(bigMovie), storage.getAll(bigUserId));
        Assertions.assertEquals(List.of(), storage.getAll(firstUserId));
    }

    /**
     * Название хранится как есть: кавычки, символы SQL и эмодзи не ломают запросы.
     */
    @Test
    void specialCharacters() {
        Movie strange = new Movie(1, "O'Brien; DROP TABLE watchlist_movies; -- 😀 \"кавычки\"", 0, 0);
        storage.add(firstUserId, strange);

        Assertions.assertEquals(unrated(strange), storage.getAll(firstUserId));
        Assertions.assertTrue(storage.remove(firstUserId, strange.id()));
    }

    /**
     * Данные лежат в базе, а не в объекте хранилища: их видит другой экземпляр, подключённый
     * к той же базе (так бот видит списки после перезапуска).
     */
    @Test
    void survivesReopen() {
        JdbcWatchlistStorage first = storage;
        first.add(1L, matrix);
        first.add(1L, avatar);
        first.add(2L, dune);

        JdbcWatchlistStorage second = newStorage();

        Assertions.assertEquals(unrated(matrix, avatar), second.getAll(1L));
        Assertions.assertEquals(unrated(dune), second.getAll(2L));
    }

    /**
     * Повторное открытие существующей базы не стирает данные и не падает на уже созданной таблице.
     */
    @Test
    void reopenKeepsData() {
        storage.add(1L, matrix);

        JdbcWatchlistStorage second = newStorage();
        second.add(1L, avatar);

        Assertions.assertEquals(unrated(matrix, avatar), second.getAll(1L));
    }

    /**
     * Оценка сохраняется у выбранного фильма и читается вместе с ним; остальные фильмы
     * остаются без оценки и сохраняют порядок.
     */
    @Test
    void rateChosenMovie() {
        storage.add(firstUserId, matrix);
        storage.add(firstUserId, avatar);
        storage.add(firstUserId, dune);

        Assertions.assertTrue(storage.rate(firstUserId, avatar.id(), 8));

        Assertions.assertEquals(List.of(new WatchlistEntry(matrix, WatchlistEntry.NOT_RATED),
                        new WatchlistEntry(avatar, 8), new WatchlistEntry(dune, WatchlistEntry.NOT_RATED)),
                storage.getAll(firstUserId));
    }

    /**
     * Повторная оценка заменяет прежнюю.
     */
    @Test
    void rateReplacesRating() {
        storage.add(firstUserId, matrix);
        storage.rate(firstUserId, matrix.id(), 4);

        Assertions.assertTrue(storage.rate(firstUserId, matrix.id(), 9));

        Assertions.assertEquals(List.of(new WatchlistEntry(matrix, 9)), storage.getAll(firstUserId));
    }

    /**
     * Фильм без оценки не считается просмотренным, а с оценкой считается.
     */
    @Test
    void watchedStatus() {
        storage.add(firstUserId, matrix);
        storage.add(firstUserId, avatar);
        storage.rate(firstUserId, avatar.id(), 6);

        List<WatchlistEntry> entries = storage.getAll(firstUserId);

        Assertions.assertFalse(entries.get(0).isWatched());
        Assertions.assertTrue(entries.get(1).isWatched());
    }

    /**
     * Оценить можно только фильм из списка: у неизвестного пользователя и для чужого фильма
     * хранилище отвечает {@code false} и ничего не создаёт.
     */
    @Test
    void rateMissing() {
        storage.add(firstUserId, matrix);

        Assertions.assertFalse(storage.rate(firstUserId, avatar.id(), 7));
        Assertions.assertFalse(storage.rate(secondUserId, matrix.id(), 7));

        Assertions.assertEquals(unrated(matrix), storage.getAll(firstUserId));
        Assertions.assertEquals(List.of(), storage.getAll(secondUserId));
    }

    /**
     * Оценка принадлежит паре «пользователь — фильм»: у второго пользователя тот же фильм
     * остаётся без оценки.
     */
    @Test
    void rateKeepsOtherUsers() {
        storage.add(firstUserId, matrix);
        storage.add(secondUserId, matrix);

        Assertions.assertTrue(storage.rate(firstUserId, matrix.id(), 10));

        Assertions.assertEquals(List.of(new WatchlistEntry(matrix, 10)), storage.getAll(firstUserId));
        Assertions.assertEquals(unrated(matrix), storage.getAll(secondUserId));
    }

    /**
     * Повторное добавление фильма, который уже в списке, не стирает его оценку.
     */
    @Test
    void readdKeepsRating() {
        storage.add(firstUserId, matrix);
        storage.rate(firstUserId, matrix.id(), 9);

        Assertions.assertFalse(storage.add(firstUserId, matrix));

        Assertions.assertEquals(List.of(new WatchlistEntry(matrix, 9)), storage.getAll(firstUserId));
    }

    /**
     * Фильм, удалённый и добавленный снова, возвращается в список без прежней оценки.
     */
    @Test
    void readdAfterRemoveResetsRating() {
        storage.add(firstUserId, matrix);
        storage.rate(firstUserId, matrix.id(), 9);
        storage.remove(firstUserId, matrix.id());

        Assertions.assertTrue(storage.add(firstUserId, matrix));

        Assertions.assertEquals(unrated(matrix), storage.getAll(firstUserId));
    }

    /**
     * Оценки лежат в базе и видны другому экземпляру хранилища, то есть переживают перезапуск бота.
     */
    @Test
    void ratingsSurviveReopen() {
        JdbcWatchlistStorage first = storage;
        first.add(1L, matrix);
        first.add(1L, avatar);
        first.rate(1L, matrix.id(), 9);

        JdbcWatchlistStorage second = newStorage();

        Assertions.assertEquals(List.of(new WatchlistEntry(matrix, 9),
                new WatchlistEntry(avatar, WatchlistEntry.NOT_RATED)), second.getAll(1L));
    }

    /**
     * Ошибки базы при чтении, добавлении, оценке и удалении превращаются в IllegalStateException
     * с понятным сообщением: таблица удалена, поэтому каждый запрос падает.
     * @throws SQLException если удалить таблицу не удалось
     */
    @Test
    void queryErrorsAreReported() throws SQLException {
        try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(),
                postgres.getUsername(), postgres.getPassword());
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DROP TABLE watchlist_movies");
        }

        IllegalStateException read = Assertions.assertThrows(IllegalStateException.class,
                () -> storage.getAll(firstUserId));
        Assertions.assertEquals("Не удалось прочитать список пользователя 1", read.getMessage());

        IllegalStateException add = Assertions.assertThrows(IllegalStateException.class,
                () -> storage.add(firstUserId, matrix));
        Assertions.assertEquals("Не удалось добавить фильм пользователю 1", add.getMessage());

        IllegalStateException rate = Assertions.assertThrows(IllegalStateException.class,
                () -> storage.rate(firstUserId, matrix.id(), 5));
        Assertions.assertEquals("Не удалось сохранить оценку пользователя 1", rate.getMessage());

        IllegalStateException remove = Assertions.assertThrows(IllegalStateException.class,
                () -> storage.remove(firstUserId, matrix.id()));
        Assertions.assertEquals("Не удалось удалить фильм у пользователя 1", remove.getMessage());
    }

    /**
     * Превращает фильмы в записи списка без оценки, в том же порядке.
     * @param movies фильмы
     * @return записи с оценкой {@link WatchlistEntry#NOT_RATED}
     */
    private List<WatchlistEntry> unrated(Movie... movies) {
        List<WatchlistEntry> entries = new ArrayList<>();
        for (Movie movie : movies) {
            entries.add(new WatchlistEntry(movie, WatchlistEntry.NOT_RATED));
        }
        return entries;
    }

    /**
     * Создаёт новый экземпляр хранилища, подключённый к базе в контейнере.
     * @return хранилище; таблица в базе создаётся, если её ещё нет
     */
    private JdbcWatchlistStorage newStorage() {
        return new JdbcWatchlistStorage(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }
}
