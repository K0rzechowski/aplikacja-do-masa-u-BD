package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Wspólne narzędzia store'ów bazy obiektowo-relacyjnej (JDBC). */
abstract class OrStoreSupport {

    protected final NamedParameterJdbcTemplate jdbc;

    protected OrStoreSupport(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Nowy loader na jedno wywołanie – współdzieli powiązane obiekty w obrębie wyniku. */
    protected OrEntityLoader loader() {
        return new OrEntityLoader(jdbc);
    }

    protected static <T> Optional<T> first(List<T> list) {
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    protected static <T> Optional<T> optional(T value) {
        return Optional.ofNullable(value);
    }

    protected static Map<String, Object> id(Object id) {
        return Map.of("id", id);
    }

    protected boolean exists(String subquery, Map<String, ?> params) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (" + subquery + ")", params, Boolean.class));
    }

    protected Long insertReturningId(String sql, MapSqlParameterSource params) {
        return jdbc.queryForObject(sql, params, Long.class);
    }

    protected void update(String sql, Map<String, ?> params) {
        jdbc.update(sql, params);
    }

    protected void update(String sql, MapSqlParameterSource params) {
        jdbc.update(sql, params);
    }
}
