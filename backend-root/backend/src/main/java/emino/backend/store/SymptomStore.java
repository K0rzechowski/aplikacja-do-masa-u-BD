package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Massage;
import emino.backend.models.Symptom;

public interface SymptomStore extends CrudStore<Symptom, Long> {

    Optional<Symptom> findByName(String name);

    List<Symptom> findByMassage(Massage massage);
}
