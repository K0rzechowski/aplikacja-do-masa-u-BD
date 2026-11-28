package emino.backend.store.objectrelational;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Company;
import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;
import emino.backend.models.MassageForSymptom;
import emino.backend.models.MassageSymptom;
import emino.backend.models.Symptom;
import emino.backend.store.MassageForSymptomStore;

/** Rekomendacje pochodzą z funkcji składowanej recommend_massages(bigint[], text). */
@Component
public class OrMassageForSymptomStore implements MassageForSymptomStore {

    private record RecommendationRow(long massageId, String massageName, long symptomId, String symptomName,
            double score, long offerId, int price, String imageUrl, long companyId, String companyName,
            String companyCity) {}

    private final NamedParameterJdbcTemplate jdbc;

    public OrMassageForSymptomStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        this.jdbc = objectRelationalJdbc;
    }

    @Override
    public List<MassageForSymptom> findBySymptomId(Long symptomId) {
        List<RecommendationRow> rows = jdbc.query(
                "SELECT * FROM recommend_massages(ARRAY[CAST(:symptomId AS bigint)])",
                Map.of("symptomId", symptomId),
                (rs, i) -> new RecommendationRow(rs.getLong("massage_id"), rs.getString("massage_name"),
                        rs.getLong("symptom_id"), rs.getString("symptom_name"),
                        rs.getDouble("effectiveness_score"), rs.getLong("offer_id"),
                        rs.getBigDecimal("price").intValue(), rs.getString("image_url"),
                        rs.getLong("company_id"), rs.getString("company_name"), rs.getString("company_city")));

        Map<Long, Company> companies = new LinkedHashMap<>();
        Map<Long, MassageForSymptom> byMassage = new LinkedHashMap<>();
        for (RecommendationRow row : rows) {
            MassageForSymptom association = byMassage.computeIfAbsent(row.massageId(), id -> {
                Massage massage = new Massage();
                massage.setId(row.massageId());
                massage.setName(row.massageName());
                massage.setMassagesForCompany(new HashSet<>());
                Symptom symptom = new Symptom();
                symptom.setId(row.symptomId());
                symptom.setName(row.symptomName());
                return MassageForSymptom.builder()
                        .id(new MassageSymptom(row.massageId(), row.symptomId()))
                        .massage(massage)
                        .symptom(symptom)
                        .effectivenessScore(row.score())
                        .build();
            });
            Company company = companies.computeIfAbsent(row.companyId(), id -> {
                Company created = new Company();
                created.setId(row.companyId());
                created.setName(row.companyName());
                created.setCity(row.companyCity());
                return created;
            });
            MassageForCompany offer = new MassageForCompany();
            offer.setId(row.offerId());
            offer.setPrice(row.price());
            offer.setImageUrl(row.imageUrl());
            offer.setCompany(company);
            offer.setMassage(association.getMassage());
            association.getMassage().getMassagesForCompany().add(offer);
        }
        return new ArrayList<>(byMassage.values());
    }

    @Override
    public void deleteBySymptomId(Long symptomId) {
        jdbc.update("DELETE FROM massage_for_symptom WHERE symptom_id = :symptomId", Map.of("symptomId", symptomId));
    }
}
