package emino.backend.store.nosql;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

import org.bson.Document;
import org.bson.types.Decimal128;

import emino.backend.models.Status;
import emino.backend.models.UserRole;

/**
 * Konwersje wartości między modelem aplikacji a dokumentami MongoDB.
 * <p>
 * Daty i godziny są zapisywane jako "czas ścienny" salonu w UTC: zmiana 14:00–15:00 to
 * {@code ISODate("...T14:00:00Z")} – tak jak w istniejących dokumentach.
 */
final class NoSqlValues {

    static final ZoneId SALON_ZONE = ZoneId.of("Europe/Warsaw");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    /** Statusy rezerwacji w bazie: oczekująca, potwierdzona, zrealizowana, odwołana. */
    static final String PENDING = "pending";
    static final String CONFIRMED = "confirmed";
    static final String COMPLETED = "completed";
    static final String CANCELLED = "cancelled";

    private NoSqlValues() {
    }

    // ---- czas ----

    static Date toDate(LocalDateTime value) {
        return value == null ? null : Date.from(value.toInstant(ZoneOffset.UTC));
    }

    static LocalDateTime toLocalDateTime(Date value) {
        return value == null ? null : LocalDateTime.ofInstant(value.toInstant(), ZoneOffset.UTC);
    }

    static Date toDate(LocalDate value) {
        return value == null ? null : toDate(value.atStartOfDay());
    }

    static LocalDate toLocalDate(Date value) {
        return value == null ? null : toLocalDateTime(value).toLocalDate();
    }

    /** Bieżący czas salonu w konwencji bazy. */
    static Date now() {
        return toDate(LocalDateTime.now(SALON_ZONE));
    }

    /** Data utworzenia notatki/opinii: dziś = bieżąca chwila, inna data = początek dnia. */
    static Date creationDate(LocalDate date) {
        if (date == null || date.equals(LocalDate.now(SALON_ZONE))) {
            return now();
        }
        return toDate(date);
    }

    static String toDb(LocalTime value) {
        return value == null ? null : value.format(HOUR);
    }

    static LocalTime toLocalTime(String value) {
        return value == null ? null : LocalTime.parse(value, HOUR);
    }

    // ---- liczby ----

    static Decimal128 toDecimal(int value) {
        return new Decimal128(BigDecimal.valueOf(value).setScale(2));
    }

    static BigDecimal toBigDecimal(Object value) {
        if (value instanceof Decimal128 decimal) {
            return decimal.bigDecimalValue();
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        return value == null ? null : new BigDecimal(value.toString());
    }

    static Double toDouble(Object value) {
        BigDecimal decimal = toBigDecimal(value);
        return decimal == null ? null : decimal.doubleValue();
    }

    // ---- wyliczenia ----

    static Status statusFromDb(String value) {
        if (value == null) {
            return null;
        }
        return switch (value) {
            case COMPLETED -> Status.COMPLETED;
            case CANCELLED -> Status.CANCELLED;
            default -> Status.RESERVED; // pending, confirmed
        };
    }

    /** Wartości statusu w bazie odpowiadające statusowi aplikacji. */
    static List<String> statusValues(Status status) {
        return switch (status) {
            case RESERVED -> List.of(PENDING, CONFIRMED);
            case COMPLETED -> List.of(COMPLETED);
            case CANCELLED -> List.of(CANCELLED);
        };
    }

    /** Status do zapisu; status RESERVED nie nadpisuje rozróżnienia oczekująca/potwierdzona. */
    static String statusToDb(Status status, String current) {
        if (status == null) {
            return current;
        }
        if (status == Status.RESERVED) {
            return PENDING.equals(current) ? PENDING : CONFIRMED;
        }
        return statusValues(status).get(0);
    }

    static UserRole roleFromDb(String value) {
        if (value == null) {
            return UserRole.USER;
        }
        return switch (value) {
            case "admin" -> UserRole.ADMIN;
            case "employee" -> UserRole.EMPLOYEE;
            default -> UserRole.USER; // client
        };
    }

    static String roleToDb(UserRole role) {
        return switch (role) {
            case ADMIN -> "admin";
            case EMPLOYEE -> "employee";
            case USER -> "client";
        };
    }

    // ---- inne ----

    /** Porównanie tekstu bez rozróżniania wielkości liter (jak citext w bazie OR). */
    static Pattern equalsIgnoreCase(String value) {
        return Pattern.compile("^" + Pattern.quote(value) + "$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    @SuppressWarnings("unchecked")
    static List<Document> embedded(Document parent, String key) {
        Object value = parent == null ? null : parent.get(key);
        return value instanceof List<?> list ? (List<Document>) list : List.of();
    }
}
