package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.embedded;

import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Massage;
import emino.backend.models.Symptom;
import emino.backend.store.SymptomStore;
import emino.backend.store.nosql.MongoIds.Kind;

/** Kolekcja symptoms – słownik objawów wyszukiwany niezależnie od masaży. */
@Component
public class NoSqlSymptomStore extends NoSqlStoreSupport implements SymptomStore {

    public NoSqlSymptomStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends Symptom> S save(S symptom) {
        if (symptom.getId() == null) {
            ObjectId id = nextId(Kind.SYMPTOM);
            mongo.insert(new Document(ID, id).append("name", symptom.getName()), Kind.SYMPTOM.collection());
            symptom.setId(MongoIds.toLong(id));
        } else {
            ObjectId id = oid(Kind.SYMPTOM, symptom.getId());
            updateFirst(Kind.SYMPTOM, byId(id), new Update().set("name", symptom.getName()));
            // Nazwa objawu jest skopiowana do masaży (massages.symptoms.symptomName)
            updateMulti(Kind.MASSAGE, query(Criteria.where("symptoms.symptomId").is(id)), new Update()
                    .set("symptoms.$[s].symptomName", symptom.getName())
                    .filterArray(Criteria.where("s.symptomId").is(id)));
        }
        return symptom;
    }

    @Override
    public Optional<Symptom> findById(Long id) {
        return Optional.ofNullable(loader().symptom(existingOid(Kind.SYMPTOM, id)));
    }

    @Override
    public List<Symptom> findAll() {
        return loader().symptoms(sortedById(query(new Criteria())));
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.SYMPTOM, id) != null;
    }

    @Override
    public void delete(Symptom symptom) {
        deleteById(symptom.getId());
    }

    @Override
    public void deleteById(Long id) {
        remove(Kind.SYMPTOM, byId(oid(Kind.SYMPTOM, id)));
    }

    @Override
    public Optional<Symptom> findByName(String name) {
        return first(loader().symptoms(sortedById(query(Criteria.where("name").is(name))).limit(1)));
    }

    /** Objawy z osadzonej tablicy masażu. */
    @Override
    public List<Symptom> findByMassage(Massage massage) {
        Document massageDoc = findOne(Kind.MASSAGE, byId(oid(Kind.MASSAGE, massage.getId())));
        List<ObjectId> symptomIds = embedded(massageDoc, "symptoms").stream()
                .map(entry -> entry.getObjectId("symptomId"))
                .toList();
        if (symptomIds.isEmpty()) {
            return List.of();
        }
        return loader().symptoms(sortedById(query(in(ID, symptomIds))));
    }
}
