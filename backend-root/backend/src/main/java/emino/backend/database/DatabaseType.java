package emino.backend.database;

/**
 * Bazy danych, między którymi aplikacja może się przełączać.
 * Nowa baza = nowa wartość + implementacje store'ów + wpis w StoreRoutingConfig.
 */
public enum DatabaseType {
    RELATIONAL("Relacyjna"),
    OBJECT_RELATIONAL("Obiektowo-relacyjna"),
    NOSQL("NoSQL (MongoDB)");

    private final String label;

    DatabaseType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
