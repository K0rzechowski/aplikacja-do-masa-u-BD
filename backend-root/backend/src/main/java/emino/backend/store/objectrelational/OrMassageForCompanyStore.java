package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Company;
import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;
import emino.backend.store.MassageForCompanyStore;

@Component
public class OrMassageForCompanyStore extends OrStoreSupport implements MassageForCompanyStore {

    public OrMassageForCompanyStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends MassageForCompany> S save(S offer) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", offer.getId())
                .addValue("companyId", offer.getCompany().getId())
                .addValue("massageId", offer.getMassage().getId())
                .addValue("price", offer.getPrice())
                .addValue("imageUrl", offer.getImageUrl());
        if (offer.getId() == null) {
            offer.setId(insertReturningId("""
                    INSERT INTO massage_for_company (company_id, massage_id, price, image_url)
                    VALUES (:companyId, :massageId, :price, :imageUrl)
                    RETURNING id""", params));
        } else {
            update("""
                    UPDATE massage_for_company
                    SET company_id = :companyId, massage_id = :massageId, price = :price, image_url = :imageUrl
                    WHERE id = :id""", params);
        }
        return offer;
    }

    @Override
    public Optional<MassageForCompany> findById(Long id) {
        return optional(loader().offer(id));
    }

    @Override
    public List<MassageForCompany> findAll() {
        return loader().offers(" ORDER BY o.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM massage_for_company WHERE id = :id", id(id));
    }

    @Override
    public void delete(MassageForCompany offer) {
        deleteById(offer.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM massage_for_company WHERE id = :id", id(id));
    }

    @Override
    public Optional<MassageForCompany> findByMassage(Massage massage) {
        return first(loader().offers(" WHERE o.massage_id = :massageId ORDER BY o.id LIMIT 1",
                Map.of("massageId", massage.getId())));
    }

    @Override
    public List<MassageForCompany> findByCompany(Company company) {
        return loader().offers(" WHERE o.company_id = :companyId ORDER BY o.id", Map.of("companyId", company.getId()));
    }

    @Override
    public List<MassageForCompany> findByCompanyCity(String city) {
        return loader().offers(" WHERE EXISTS (SELECT 1 FROM branch_office b WHERE b.company_id = o.company_id"
                + " AND lower((b.address).city) = lower(:city)) ORDER BY o.id", Map.of("city", city));
    }

    @Override
    public List<MassageForCompany> findByEmployeeId(Long employeeId) {
        return loader().offers(" WHERE o.id IN (SELECT h.massage_for_company_id FROM handled_massage h"
                + " WHERE h.employee_id = :employeeId) ORDER BY o.id", Map.of("employeeId", employeeId));
    }
}
