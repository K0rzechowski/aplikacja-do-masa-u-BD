package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Massage;
import emino.backend.models.Symptom;
import emino.backend.store.SymptomStore;

@Component
public class OrSymptomStore extends OrStoreSupport implements SymptomStore {

    public OrSymptomStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Symptom> S save(S symptom) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", symptom.getId())
                .addValue("name", symptom.getName());
        if (symptom.getId() == null) {
            symptom.setId(insertReturningId("INSERT INTO symptom (name) VALUES (:name) RETURNING id", params));
        } else {
            update("UPDATE symptom SET name = :name WHERE id = :id", params);
        }
        return symptom;
    }

    @Override
    public Optional<Symptom> findById(Long id) {
        return optional(loader().symptom(id));
    }

    @Override
    public List<Symptom> findAll() {
        return loader().symptoms(" ORDER BY s.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM symptom WHERE id = :id", id(id));
    }

    @Override
    public void delete(Symptom symptom) {
        deleteById(symptom.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM symptom WHERE id = :id", id(id));
    }

    @Override
    public Optional<Symptom> findByName(String name) {
        return first(loader().symptoms(" WHERE s.name = :name ORDER BY s.id LIMIT 1", Map.of("name", name)));
    }

    @Override
    public List<Symptom> findByMassage(Massage massage) {
        return loader().symptoms(" WHERE s.id IN (SELECT ms.symptom_id FROM massage_for_symptom ms"
                + " WHERE ms.massage_id = :massageId) ORDER BY s.id", Map.of("massageId", massage.getId()));
    }
}
