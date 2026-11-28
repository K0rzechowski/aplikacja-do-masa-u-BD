package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Massage;
import emino.backend.models.Symptom;

public interface MassageStore extends CrudStore<Massage, Long> {

    Optional<Massage> findByName(String name);

    List<Massage> findBySymptom(Symptom symptom);
}
