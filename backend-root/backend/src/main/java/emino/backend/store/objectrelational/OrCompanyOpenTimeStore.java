package emino.backend.store.objectrelational;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.BranchOffice;
import emino.backend.models.CompanyOpenTime;
import emino.backend.store.CompanyOpenTimeStore;

/**
 * Godziny otwarcia to tablica opening_hours_t[] w branch_office (osobno dla każdego dnia).
 * Aplikacja operuje jednym przedziałem godzin, więc zapis ustawia go dla wszystkich dni,
 * a odczyt zwraca przedział z pierwszego dnia. Identyfikator = id placówki.
 */
@Component
public class OrCompanyOpenTimeStore extends OrStoreSupport implements CompanyOpenTimeStore {

    private record Hours(long branchOfficeId, LocalTime open, LocalTime close) {}

    public OrCompanyOpenTimeStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends CompanyOpenTime> S save(S openTime) {
        Long branchOfficeId = openTime.getBranchOffice().getId();
        update("""
                UPDATE branch_office
                SET opening_hours = ARRAY(
                    SELECT ROW(d, CAST(:open AS time), CAST(:close AS time))::opening_hours_t
                    FROM generate_series(1, 7) AS d
                    ORDER BY d)
                WHERE id = :branchOfficeId""",
                new MapSqlParameterSource()
                        .addValue("branchOfficeId", branchOfficeId)
                        .addValue("open", openTime.getOpenTime())
                        .addValue("close", openTime.getCloseTime()));
        openTime.setId(branchOfficeId);
        return openTime;
    }

    @Override
    public Optional<CompanyOpenTime> findByBranchOfficeId(Long branchOfficeId) {
        return first(find(" AND b.id = :branchOfficeId", Map.of("branchOfficeId", branchOfficeId)));
    }

    @Override
    public Optional<CompanyOpenTime> findById(Long id) {
        return findByBranchOfficeId(id);
    }

    @Override
    public List<CompanyOpenTime> findAll() {
        return find("", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM branch_office WHERE id = :id AND cardinality(opening_hours) > 0", id(id));
    }

    @Override
    public void delete(CompanyOpenTime openTime) {
        deleteById(openTime.getBranchOffice().getId());
    }

    @Override
    public void deleteById(Long id) {
        update("UPDATE branch_office SET opening_hours = '{}' WHERE id = :id", id(id));
    }

    private List<CompanyOpenTime> find(String condition, Map<String, ?> params) {
        List<Hours> rows = jdbc.query("""
                SELECT DISTINCT ON (b.id) b.id, h.open_time, h.close_time
                FROM branch_office b, unnest(b.opening_hours) AS h
                WHERE true""" + condition + " ORDER BY b.id, h.day_of_week",
                params,
                (rs, i) -> new Hours(rs.getLong("id"), rs.getObject("open_time", LocalTime.class),
                        rs.getObject("close_time", LocalTime.class)));
        OrEntityLoader loader = loader();
        return rows.stream().map(row -> {
            BranchOffice branchOffice = loader.branchOffice(row.branchOfficeId());
            return CompanyOpenTime.builder()
                    .id(row.branchOfficeId())
                    .branchOffice(branchOffice)
                    .openTime(row.open())
                    .closeTime(row.close())
                    .build();
        }).toList();
    }
}
