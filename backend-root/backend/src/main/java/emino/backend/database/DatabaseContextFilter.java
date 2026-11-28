package emino.backend.database;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Odczytuje nagłówek {@value #HEADER} i ustawia bazę danych dla żądania.
 * Działa przed Spring Security, bo uwierzytelnianie JWT też czyta użytkownika z bazy.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DatabaseContextFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Database";

    public DatabaseContextFilter(@Value("${app.database.default:RELATIONAL}") DatabaseType defaultType) {
        DatabaseContext.setDefault(defaultType);
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        DatabaseContext.set(parse(request.getHeader(HEADER)));
        try {
            filterChain.doFilter(request, response);
        } finally {
            DatabaseContext.clear();
        }
    }

    private DatabaseType parse(String value) {
        if (value == null || value.isBlank()) {
            return DatabaseContext.getDefault();
        }
        try {
            return DatabaseType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return DatabaseContext.getDefault();
        }
    }
}
