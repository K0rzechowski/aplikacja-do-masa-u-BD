package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Massage;
import emino.backend.models.Symptom;
import emino.backend.store.MassageStore;

@Component
public class OrMassageStore extends OrStoreSupport implements MassageStore {

    public OrMassageStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Massage> S save(S massage) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", massage.getId())
                .addValue("name", massage.getName());
        if (massage.getId() == null) {
            massage.setId(insertReturningId("INSERT INTO massage (name) VALUES (:name) RETURNING id", params));
        } else {
            update("UPDATE massage SET name = :name WHERE id = :id", params);
        }
        return massage;
    }

    @Override
    public Optional<Massage> findById(Long id) {
        return optional(loader().massage(id));
    }

    @Override
    public List<Massage> findAll() {
        return loader().massages(" ORDER BY m.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM massage WHERE id = :id", id(id));
    }

    @Override
    public void delete(Massage massage) {
        deleteById(massage.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM massage WHERE id = :id", id(id));
    }

    @Override
    public Optional<Massage> findByName(String name) {
        return first(loader().massages(" WHERE m.name = :name", Map.of("name", name)));
    }

    @Override
    public List<Massage> findBySymptom(Symptom symptom) {
        return loader().massages(" WHERE m.id IN (SELECT ms.massage_id FROM massage_for_symptom ms"
                + " WHERE ms.symptom_id = :symptomId) ORDER BY m.id", Map.of("symptomId", symptom.getId()));
    }
}
