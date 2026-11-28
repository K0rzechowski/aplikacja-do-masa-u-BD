package emino.backend.database;

import java.util.EnumMap;
import java.util.Map;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.TransactionStatus;

/**
 * Deleguje {@code @Transactional} do menedżera transakcji bazy wybranej w {@link DatabaseContext}.
 */
public class RoutingTransactionManager implements PlatformTransactionManager {

    private final Map<DatabaseType, PlatformTransactionManager> managers;

    public RoutingTransactionManager(Map<DatabaseType, PlatformTransactionManager> managers) {
        this.managers = new EnumMap<>(managers);
    }

    @Override
    public TransactionStatus getTransaction(TransactionDefinition definition) throws TransactionException {
        return current().getTransaction(definition);
    }

    @Override
    public void commit(TransactionStatus status) throws TransactionException {
        current().commit(status);
    }

    @Override
    public void rollback(TransactionStatus status) throws TransactionException {
        current().rollback(status);
    }

    private PlatformTransactionManager current() {
        DatabaseType type = DatabaseContext.current();
        PlatformTransactionManager manager = managers.get(type);
        if (manager == null) {
            throw new DatabaseUnavailableException(type);
        }
        return manager;
    }
}
