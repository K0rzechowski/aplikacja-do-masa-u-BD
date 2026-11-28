package emino.backend.store.objectrelational;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.NoteFromVisit;
import emino.backend.store.NoteFromVisitStore;

/** date_of_creation to timestamptz; aplikacja widzi samą datę (w strefie Europe/Warsaw). */
@Component
public class OrNoteFromVisitStore extends OrStoreSupport implements NoteFromVisitStore {

    static final String CREATED_AT = """
            CASE WHEN CAST(:date AS date) IS NULL
                   OR CAST(:date AS date) = (now() AT TIME ZONE 'Europe/Warsaw')::date
                 THEN now()
                 ELSE CAST(:date AS date)::timestamp AT TIME ZONE 'Europe/Warsaw'
            END""";

    public OrNoteFromVisitStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends NoteFromVisit> S save(S note) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", note.getId())
                .addValue("reservationId", note.getReservation().getId())
                .addValue("content", note.getContent())
                .addValue("date", note.getDateOfCreation());
        if (note.getId() == null) {
            note.setId(insertReturningId("INSERT INTO note_from_visit (reservation_id, content, date_of_creation)"
                    + " VALUES (:reservationId, :content, " + CREATED_AT + ") RETURNING id", params));
        } else {
            update("UPDATE note_from_visit SET content = :content WHERE id = :id", params);
        }
        return note;
    }

    @Override
    public Optional<NoteFromVisit> findById(Long id) {
        return optional(loader().note(id));
    }

    @Override
    public List<NoteFromVisit> findAll() {
        return loader().notes(" ORDER BY n.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM note_from_visit WHERE id = :id", id(id));
    }

    @Override
    public void delete(NoteFromVisit note) {
        deleteById(note.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM note_from_visit WHERE id = :id", id(id));
    }

    @Override
    public Optional<NoteFromVisit> findByReservationId(Long reservationId) {
        return first(loader().notes(" WHERE n.reservation_id = :reservationId", Map.of("reservationId", reservationId)));
    }

    @Override
    public List<NoteFromVisit> findByReservationCustomerId(Long customerId) {
        return loader().notes(" WHERE n.reservation_id IN (SELECT r.id FROM reservation r"
                + " WHERE r.customer_id = :customerId) ORDER BY n.date_of_creation DESC", Map.of("customerId", customerId));
    }

    @Override
    public List<NoteFromVisit> findByDateOfCreation(LocalDate dateOfCreation) {
        return loader().notes(" WHERE (n.date_of_creation AT TIME ZONE 'Europe/Warsaw')::date = :date"
                + " ORDER BY n.date_of_creation DESC", Map.of("date", dateOfCreation));
    }
}
