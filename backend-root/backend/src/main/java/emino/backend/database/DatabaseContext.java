package emino.backend.database;

/**
 * Baza danych wybrana dla bieżącego żądania (ustawiana przez {@link DatabaseContextFilter}).
 */
public final class DatabaseContext {

    private static final ThreadLocal<DatabaseType> CURRENT = new ThreadLocal<>();
    private static volatile DatabaseType defaultType = DatabaseType.RELATIONAL;

    private DatabaseContext() {
    }

    public static DatabaseType current() {
        DatabaseType type = CURRENT.get();
        return type != null ? type : defaultType;
    }

    public static void set(DatabaseType type) {
        CURRENT.set(type);
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static DatabaseType getDefault() {
        return defaultType;
    }

    static void setDefault(DatabaseType type) {
        defaultType = type;
    }
}
