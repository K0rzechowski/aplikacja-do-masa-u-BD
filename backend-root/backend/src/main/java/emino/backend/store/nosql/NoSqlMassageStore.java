package emino.backend.store.nosql;

import java.util.ArrayList;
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
import emino.backend.store.MassageStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Kolekcja massages – masaż z osadzoną tablicą skuteczności dla objawów
 * symptoms [{symptomId, symptomName, effectivenessScore}].
 */
@Component
public class NoSqlMassageStore extends NoSqlStoreSupport implements MassageStore {

    public NoSqlMassageStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends Massage> S save(S massage) {
        if (massage.getId() == null) {
            ObjectId id = nextId(Kind.MASSAGE);
            mongo.insert(new Document(ID, id)
                    .append("name", massage.getName())
                    .append("symptoms", new ArrayList<>()), Kind.MASSAGE.collection());
            massage.setId(MongoIds.toLong(id));
        } else {
            ObjectId id = oid(Kind.MASSAGE, massage.getId());
            updateFirst(Kind.MASSAGE, byId(id), new Update().set("name", massage.getName()));
            // Nazwa masażu jest skopiowana do ofert firm (offers.massageName)
            updateMulti(Kind.OFFER, query(Criteria.where("massageId").is(id)),
                    new Update().set("massageName", massage.getName()));
        }
        return massage;
    }

    @Override
    public Optional<Massage> findById(Long id) {
        return Optional.ofNullable(loader().massage(existingOid(Kind.MASSAGE, id)));
    }

    @Override
    public List<Massage> findAll() {
        return loader().massages(sortedById(query(new Criteria())));
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.MASSAGE, id) != null;
    }

    @Override
    public void delete(Massage massage) {
        deleteById(massage.getId());
    }

    @Override
    public void deleteById(Long id) {
        ObjectId massageId = oid(Kind.MASSAGE, id);
        // Jak brak ON DELETE CASCADE przy massage_for_company.massage_id w schemacie relacyjnym
        if (exists(Kind.OFFER, query(Criteria.where("massageId").is(massageId)))) {
            throw new IllegalStateException("Nie można usunąć masażu, który występuje w ofertach firm");
        }
        remove(Kind.MASSAGE, byId(massageId));
    }

    @Override
    public Optional<Massage> findByName(String name) {
        return first(loader().massages(sortedById(query(Criteria.where("name").is(name))).limit(1)));
    }

    @Override
    public List<Massage> findBySymptom(Symptom symptom) {
        return loader().massages(sortedById(query(
                Criteria.where("symptoms.symptomId").is(oid(Kind.SYMPTOM, symptom.getId())))));
    }
}
