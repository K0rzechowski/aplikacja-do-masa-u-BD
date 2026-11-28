package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Company;
import emino.backend.store.CompanyStore;

/**
 * Firma nie ma kolumny city – miasto wylicza funkcja company_city(company)
 * (miasto pierwszej placówki), a "firma w mieście X" oznacza firmę z placówką w X.
 */
@Component
public class OrCompanyStore extends OrStoreSupport implements CompanyStore {

    private static final String IN_CITY =
            "EXISTS (SELECT 1 FROM branch_office b WHERE b.company_id = c.id AND lower((b.address).city) = lower(:city))";

    public OrCompanyStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Company> S save(S company) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", company.getId())
                .addValue("name", company.getName());
        if (company.getId() == null) {
            company.setId(insertReturningId("INSERT INTO company (name) VALUES (:name) RETURNING id", params));
        } else {
            update("UPDATE company SET name = :name WHERE id = :id", params);
        }
        return company;
    }

    @Override
    public Optional<Company> findById(Long id) {
        return optional(loader().company(id));
    }

    @Override
    public List<Company> findAll() {
        return loader().companies(" ORDER BY c.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM company WHERE id = :id", id(id));
    }

    @Override
    public void delete(Company company) {
        deleteById(company.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM company WHERE id = :id", id(id));
    }

    @Override
    public Optional<Company> findByNameAndCity(String name, String city) {
        return first(loader().companies(" WHERE c.name = :name AND " + IN_CITY + " ORDER BY c.id LIMIT 1",
                Map.of("name", name, "city", city)));
    }

    @Override
    public List<Company> findByCity(String city) {
        return loader().companies(" WHERE " + IN_CITY + " ORDER BY c.id", Map.of("city", city));
    }
}
