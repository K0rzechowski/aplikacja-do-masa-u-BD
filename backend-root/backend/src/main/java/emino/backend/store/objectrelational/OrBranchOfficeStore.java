package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.BranchOffice;
import emino.backend.store.BranchOfficeStore;

/** Adres placówki jest przechowywany jako typ złożony address_t (street, city, postal_code). */
@Component
public class OrBranchOfficeStore extends OrStoreSupport implements BranchOfficeStore {

    public OrBranchOfficeStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends BranchOffice> S save(S branchOffice) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", branchOffice.getId())
                .addValue("companyId", branchOffice.getCompany().getId())
                .addValue("name", branchOffice.getName())
                .addValue("street", branchOffice.getAddress())
                .addValue("city", branchOffice.getCity());
        if (branchOffice.getId() == null) {
            branchOffice.setId(insertReturningId("""
                    INSERT INTO branch_office (company_id, name, address)
                    VALUES (:companyId, :name, ROW(:street, :city, NULL)::address_t)
                    RETURNING id""", params));
        } else {
            update("""
                    UPDATE branch_office
                    SET company_id = :companyId,
                        name = :name,
                        address = ROW(:street, :city, (address).postal_code)::address_t
                    WHERE id = :id""", params);
        }
        return branchOffice;
    }

    @Override
    public Optional<BranchOffice> findById(Long id) {
        return optional(loader().branchOffice(id));
    }

    @Override
    public List<BranchOffice> findAll() {
        return loader().branchOffices(" ORDER BY b.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM branch_office WHERE id = :id", id(id));
    }

    @Override
    public void delete(BranchOffice branchOffice) {
        deleteById(branchOffice.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM branch_office WHERE id = :id", id(id));
    }

    @Override
    public List<BranchOffice> findByCompanyId(Long companyId) {
        return loader().branchOffices(" WHERE b.company_id = :companyId ORDER BY b.id", Map.of("companyId", companyId));
    }
}
