package emino.backend.store;

import java.util.List;

import emino.backend.models.MassageForSymptom;

public interface MassageForSymptomStore {

    /**
     * Skuteczność masaży dla objawu. Zwracany masaż ma wypełnione
     * {@code massagesForCompany} (oferty firm wraz z firmą).
     */
    List<MassageForSymptom> findBySymptomId(Long symptomId);

    void deleteBySymptomId(Long symptomId);
}
