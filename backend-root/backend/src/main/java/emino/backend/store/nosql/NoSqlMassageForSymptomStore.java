package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.embedded;
import static emino.backend.store.nosql.NoSqlValues.toDouble;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;
import emino.backend.models.MassageForSymptom;
import emino.backend.models.MassageSymptom;
import emino.backend.models.Symptom;
import emino.backend.store.MassageForSymptomStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Powiązanie masaż–objaw nie ma osobnej kolekcji: skuteczność jest osadzona w dokumencie masażu
 * (massages.symptoms). Rekomendacje = masaże z danym objawem + ich oferty z kolekcji offers.
 */
@Component
public class NoSqlMassageForSymptomStore extends NoSqlStoreSupport implements MassageForSymptomStore {

    public NoSqlMassageForSymptomStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    public List<MassageForSymptom> findBySymptomId(Long symptomId) {
        ObjectId symptomOid = oid(Kind.SYMPTOM, symptomId);
        NoSqlEntityLoader loader = loader();
        Symptom symptom = loader.symptom(symptomOid);
        List<Document> massageDocs = loader.documents(Kind.MASSAGE,
                query(Criteria.where("symptoms.symptomId").is(symptomOid)));
        if (symptom == null || massageDocs.isEmpty()) {
            return List.of();
        }

        List<ObjectId> massageIds = massageDocs.stream().map(doc -> doc.getObjectId(ID)).toList();
        List<MassageForCompany> offers = loader.offers(sortedById(query(in("massageId", massageIds))));

        List<MassageForSymptom> result = new ArrayList<>();
        for (Document massageDoc : massageDocs) {
            Massage massage = loader.massage(massageDoc);
            massage.setMassagesForCompany(new HashSet<>(offers.stream()
                    .filter(offer -> offer.getMassage() == massage)
                    .toList()));
            Double score = embedded(massageDoc, "symptoms").stream()
                    .filter(entry -> symptomOid.equals(entry.getObjectId("symptomId")))
                    .map(entry -> toDouble(entry.get("effectivenessScore")))
                    .findFirst().orElse(null);
            result.add(MassageForSymptom.builder()
                    .id(new MassageSymptom(massage.getId(), symptom.getId()))
                    .massage(massage)
                    .symptom(symptom)
                    .effectivenessScore(score)
                    .build());
        }
        result.sort(Comparator.comparing(MassageForSymptom::getEffectivenessScore,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    @Override
    public void deleteBySymptomId(Long symptomId) {
        ObjectId symptomOid = oid(Kind.SYMPTOM, symptomId);
        updateMulti(Kind.MASSAGE, query(Criteria.where("symptoms.symptomId").is(symptomOid)),
                new Update().pull("symptoms", new Document("symptomId", symptomOid)));
    }
}
