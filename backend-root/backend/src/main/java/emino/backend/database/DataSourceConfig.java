package emino.backend.database;

import java.util.Map;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import jakarta.persistence.EntityManagerFactory;

/**
 * Źródła danych:
 * <ul>
 *   <li>relacyjne (spring.datasource.*) – obsługiwane przez JPA/Hibernate,</li>
 *   <li>obiektowo-relacyjne (app.datasource.object-relational.*) – obsługiwane przez JDBC,
 *       bo korzysta z typów złożonych, tablic, zakresów i dziedziczenia tabel PostgreSQL,</li>
 *   <li>NoSQL (spring.data.mongodb.*) – MongoDB obsługiwane przez MongoTemplate (konfiguracja w MongoConfig).</li>
 * </ul>
 */
@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties relationalDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.hikari")
    public HikariDataSource relationalDataSource(DataSourceProperties relationalDataSourceProperties) {
        return relationalDataSourceProperties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean
    @ConfigurationProperties("app.datasource.object-relational")
    public DataSourceProperties objectRelationalDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @ConfigurationProperties("app.datasource.object-relational.hikari")
    public HikariDataSource objectRelationalDataSource(
            @Qualifier("objectRelationalDataSourceProperties") DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean
    public NamedParameterJdbcTemplate objectRelationalJdbc(
            @Qualifier("objectRelationalDataSource") DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

    @Bean
    @Primary
    public PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory,
            @Qualifier("objectRelationalDataSource") DataSource objectRelationalDataSource,
            MongoDatabaseFactory mongoDatabaseFactory) {
        return new RoutingTransactionManager(Map.of(
                DatabaseType.RELATIONAL, new JpaTransactionManager(entityManagerFactory),
                DatabaseType.OBJECT_RELATIONAL, new DataSourceTransactionManager(objectRelationalDataSource),
                // Transakcje wielodokumentowe – wymagają replica setu (Atlas spełnia ten warunek)
                DatabaseType.NOSQL, new MongoTransactionManager(mongoDatabaseFactory)));
    }
}
