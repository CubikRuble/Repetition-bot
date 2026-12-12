package org.example.storage;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.catalog.Movie;

/**
 * Реализация хранилища на JDBC для сервера баз данных PostgreSQL: списки пользователей лежат
 * в таблице (фильм сохраняется целиком, вместе с идентификатором Кинопоиска и оценкой пользователя)
 * и не пропадают после перезапуска бота. База работает отдельным сервером (в проекте её поднимает
 * Docker Compose), а не файлом рядом с программой. Класс сам управляет соединениями: каждая операция
 * открывает своё соединение и закрывает его до возврата, поэтому снаружи нечего закрывать,
 * а общего состояния, которое нужно защищать блокировками, нет.
 */
public class JdbcWatchlistStorage implements WatchlistStorage {

    /** Название столбца с оценкой пользователя. */
    private static final String RATING_COLUMN = "user_rating";

    /**
     * Запрос, создающий таблицу фильмов, если её ещё нет. Порядок добавления задаёт столбец id,
     * а пара (user_id, movie_id) уникальна: один фильм Кинопоиска не попадает в список дважды.
     * Столбец user_rating хранит оценку пользователя, 0 означает «не оценён».
     */
    private static final String CREATE_TABLE_SQL = "CREATE TABLE IF NOT EXISTS watchlist_movies ("
            + "id BIGSERIAL PRIMARY KEY, user_id BIGINT NOT NULL, movie_id BIGINT NOT NULL, "
            + "title TEXT NOT NULL, year INTEGER NOT NULL, rating DOUBLE PRECISION NOT NULL, "
            + "user_rating INTEGER NOT NULL DEFAULT 0, UNIQUE (user_id, movie_id))";

    /** Запрос на получение фильмов пользователя вместе с оценками в порядке добавления. */
    private static final String SELECT_SQL = "SELECT movie_id, title, year, rating, user_rating FROM watchlist_movies WHERE user_id = ? ORDER BY id";

    /** Запрос на получение оценённых фильмов всех пользователей, кроме указанного. */
    private static final String SELECT_RATED_BY_OTHERS_SQL = "SELECT user_id, movie_id, title, year, rating, user_rating "
            + "FROM watchlist_movies WHERE user_id <> ? AND user_rating > 0 ORDER BY user_id, id";

    /** Запрос на сохранение оценки фильма пользователя; прежняя оценка заменяется. */
    private static final String RATE_SQL = "UPDATE watchlist_movies SET user_rating = ? WHERE user_id = ? AND movie_id = ?";

    /** Запрос на добавление фильма; повторное добавление того же фильма игнорируется. */
    private static final String INSERT_SQL = "INSERT INTO watchlist_movies (user_id, movie_id, title, year, rating) VALUES (?, ?, ?, ?, ?) ON CONFLICT (user_id, movie_id) DO NOTHING";

    /** Запрос на удаление фильма пользователя по идентификатору Кинопоиска. */
    private static final String DELETE_SQL = "DELETE FROM watchlist_movies WHERE user_id = ? AND movie_id = ?";

    /** Адрес базы данных в формате JDBC. */
    private final String jdbcUrl;

    /** Имя пользователя базы данных. */
    private final String user;

    /** Пароль пользователя базы данных. */
    private final String password;

    /**
     * Запоминает параметры подключения и создаёт таблицу, если её ещё нет.
     * @param jdbcUrl адрес базы данных, например {@code jdbc:postgresql://localhost:5432/moviebot}
     * @param user имя пользователя базы данных
     * @param password пароль пользователя базы данных
     * @throws IllegalStateException если к базе не удалось подключиться или подготовить её
     */
    public JdbcWatchlistStorage(String jdbcUrl, String user, String password) {
        this.jdbcUrl = jdbcUrl;
        this.user = user;
        this.password = password;
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(CREATE_TABLE_SQL);
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось подготовить базу данных " + jdbcUrl, e);
        }
    }

    /**
     * Возвращает неизменяемый список записей пользователя в порядке добавления.
     * @param userId идентификатор пользователя
     * @return фильмы пользователя с оценками; пустой список, если у пользователя нет фильмов
     * @throws IllegalStateException если запрос к базе не удался
     */
    @Override
    public List<WatchlistEntry> getAll(long userId) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_SQL)) {
            statement.setLong(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                List<WatchlistEntry> entries = new ArrayList<>();
                while (rows.next()) {
                    Movie movie = new Movie(rows.getLong("movie_id"), rows.getString("title"),
                            rows.getInt("year"), rows.getDouble("rating"));
                    entries.add(new WatchlistEntry(movie, rows.getInt(RATING_COLUMN)));
                }
                return List.copyOf(entries);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось прочитать список пользователя " + userId, e);
        }
    }

    /**
     * Возвращает оценённые фильмы всех пользователей, кроме указанного, сгруппированные по пользователям.
     * @param userId идентификатор пользователя, чьи записи исключаются
     * @return неизменяемая таблица: идентификатор пользователя и его оценённые фильмы
     * @throws IllegalStateException если запрос к базе не удался
     */
    @Override
    public Map<Long, List<WatchlistEntry>> getRatedByOthers(long userId) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_RATED_BY_OTHERS_SQL)) {
            statement.setLong(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                Map<Long, List<WatchlistEntry>> byUser = new LinkedHashMap<>();
                while (rows.next()) {
                    Movie movie = new Movie(rows.getLong("movie_id"), rows.getString("title"),
                            rows.getInt("year"), rows.getDouble("rating"));
                    byUser.computeIfAbsent(rows.getLong("user_id"), id -> new ArrayList<>())
                            .add(new WatchlistEntry(movie, rows.getInt(RATING_COLUMN)));
                }
                return Map.copyOf(byUser);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось прочитать оценки других пользователей", e);
        }
    }

    /**
     * Добавляет фильм в конец списка пользователя, если его там ещё нет.
     * @param userId идентификатор пользователя
     * @param movie фильм, который сохраняется целиком
     * @return {@code true}, если фильм добавлен; {@code false}, если он уже был в списке
     * @throws IllegalStateException если запись в базу не удалась
     */
    @Override
    public boolean add(long userId, Movie movie) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setLong(1, userId);
            statement.setLong(2, movie.id());
            statement.setString(3, movie.title());
            statement.setInt(4, movie.year());
            statement.setDouble(5, movie.rating());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось добавить фильм пользователю " + userId, e);
        }
    }

    /**
     * Сохраняет оценку фильма из списка пользователя; прежняя оценка заменяется.
     * @param userId идентификатор пользователя
     * @param movieId идентификатор фильма на Кинопоиске
     * @param rating оценка пользователя от 1 до 10
     * @return {@code true}, если фильм был в списке и оценка сохранена
     * @throws IllegalStateException если запись в базу не удалась
     */
    @Override
    public boolean rate(long userId, long movieId, int rating) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(RATE_SQL)) {
            statement.setInt(1, rating);
            statement.setLong(2, userId);
            statement.setLong(3, movieId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось сохранить оценку пользователя " + userId, e);
        }
    }

    /**
     * Удаляет фильм из списка пользователя.
     * @param userId идентификатор пользователя
     * @param movieId идентификатор фильма на Кинопоиске
     * @return {@code true}, если фильм был найден и удалён
     * @throws IllegalStateException если запрос к базе не удался
     */
    @Override
    public boolean remove(long userId, long movieId) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {
            statement.setLong(1, userId);
            statement.setLong(2, movieId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось удалить фильм у пользователя " + userId, e);
        }
    }

    /**
     * Открывает новое соединение с базой данных. Закрывает его тот, кто вызвал метод.
     * @return открытое соединение
     * @throws SQLException если соединение открыть не удалось
     */
    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, user, password);
    }
}
