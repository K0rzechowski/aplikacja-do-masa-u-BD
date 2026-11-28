package emino.backend.database;

import java.sql.Connection;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Informacja dla frontendu: jakie bazy są dostępne i która jest używana w tym żądaniu.
 */
@RestController
@RequestMapping("/api/database")
@CrossOrigin(origins = "http://localhost:4200", allowCredentials = "true")
public class DatabaseController {

    private final Map<DatabaseType, DataSource> dataSources;

    public DatabaseController(@Qualifier("relationalDataSource") DataSource relational,
            @Qualifier("objectRelationalDataSource") DataSource objectRelational) {
        this.dataSources = Map.of(
                DatabaseType.RELATIONAL, relational,
                DatabaseType.OBJECT_RELATIONAL, objectRelational);
    }

    public record DatabaseInfo(DatabaseType type, String label, boolean available) {
    }

    public record DatabaseStatus(DatabaseType current, DatabaseType defaultType, List<DatabaseInfo> databases) {
    }

    @GetMapping
    public ResponseEntity<DatabaseStatus> getStatus() {
        List<DatabaseInfo> databases = Arrays.stream(DatabaseType.values())
                .map(type -> new DatabaseInfo(type, type.getLabel(), isAvailable(type)))
                .toList();
        return ResponseEntity.ok(new DatabaseStatus(DatabaseContext.current(), DatabaseContext.getDefault(), databases));
    }

    private boolean isAvailable(DatabaseType type) {
        DataSource dataSource = dataSources.get(type);
        if (dataSource == null) {
            return false;
        }
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (Exception ex) {
            return false;
        }
    }
}
