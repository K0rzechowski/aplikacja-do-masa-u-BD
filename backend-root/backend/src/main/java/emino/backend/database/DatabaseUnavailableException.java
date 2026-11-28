package emino.backend.database;

public class DatabaseUnavailableException extends RuntimeException {
    public DatabaseUnavailableException(DatabaseType type) {
        super("Baza danych \"" + type.getLabel() + "\" nie jest obsługiwana przez tę operację");
    }
}
