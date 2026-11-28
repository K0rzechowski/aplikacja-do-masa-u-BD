package emino.backend.store;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import emino.backend.models.NoteFromVisit;

public interface NoteFromVisitStore extends CrudStore<NoteFromVisit, Long> {

    Optional<NoteFromVisit> findByReservationId(Long reservationId);

    List<NoteFromVisit> findByReservationCustomerId(Long customerId);

    List<NoteFromVisit> findByDateOfCreation(LocalDate dateOfCreation);
}
