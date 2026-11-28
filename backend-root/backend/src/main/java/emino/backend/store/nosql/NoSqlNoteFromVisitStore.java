package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.creationDate;
import static emino.backend.store.nosql.NoSqlValues.embedded;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.NoteFromVisit;
import emino.backend.store.NoteFromVisitStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Notatki są osadzone w rezerwacji (reservations.notes [{content, dateOfCreation}]) – zawsze
 * odczytywane razem z nią. Aplikacja zna jedną notatkę na rezerwację (ostatnią z tablicy),
 * więc identyfikator notatki = identyfikator rezerwacji.
 */
@Component
public class NoSqlNoteFromVisitStore extends NoSqlStoreSupport implements NoteFromVisitStore {

    private static final Criteria HAS_NOTES = Criteria.where("notes.0").exists(true);
    private static final Comparator<NoteFromVisit> NEWEST_FIRST = Comparator
            .comparing(NoteFromVisit::getDateOfCreation, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(NoteFromVisit::getId, Comparator.reverseOrder());

    public NoSqlNoteFromVisitStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends NoteFromVisit> S save(S note) {
        Long reservationId = note.getId() != null ? note.getId() : note.getReservation().getId();
        ObjectId id = oid(Kind.RESERVATION, reservationId);
        Document reservation = findOne(Kind.RESERVATION, byId(id));
        int count = embedded(reservation, "notes").size();

        Update push = new Update().push("notes", new Document()
                .append("content", note.getContent())
                .append("dateOfCreation", creationDate(note.getDateOfCreation())));
        if (note.getId() == null) {
            // Jedna notatka na rezerwację (jak UNIQUE reservation_id w schemacie relacyjnym);
            // warunek w zapytaniu sprawia, że sprawdzenie i dopisanie są jedną operacją
            long matched = mongo.updateFirst(query(Criteria.where(ID).is(id).and("notes.0").exists(false)),
                    push, Kind.RESERVATION.collection()).getMatchedCount();
            if (matched == 0) {
                throw new IllegalStateException("Do tej wizyty istnieje już notatka");
            }
        } else if (count == 0) {
            updateFirst(Kind.RESERVATION, byId(id), push);
        } else {
            updateFirst(Kind.RESERVATION, byId(id),
                    new Update().set("notes." + (count - 1) + ".content", note.getContent()));
        }
        note.setId(reservationId);
        return note;
    }

    @Override
    public Optional<NoteFromVisit> findById(Long id) {
        return findByReservationId(id);
    }

    @Override
    public List<NoteFromVisit> findAll() {
        return find(HAS_NOTES);
    }

    @Override
    public boolean existsById(Long id) {
        return exists(Kind.RESERVATION, query(Criteria.where(ID).is(oid(Kind.RESERVATION, id)).and("notes.0").exists(true)));
    }

    @Override
    public void delete(NoteFromVisit note) {
        deleteById(note.getId());
    }

    /** Usuwa notatkę widoczną w aplikacji, czyli ostatni element tablicy. */
    @Override
    public void deleteById(Long id) {
        updateFirst(Kind.RESERVATION, byId(oid(Kind.RESERVATION, id)), new Update().pop("notes", Update.Position.LAST));
    }

    @Override
    public Optional<NoteFromVisit> findByReservationId(Long reservationId) {
        NoSqlEntityLoader loader = loader();
        Document reservation = first(loader.documents(Kind.RESERVATION,
                byId(existingOid(Kind.RESERVATION, reservationId)))).orElse(null);
        return reservation == null ? Optional.empty() : Optional.ofNullable(loader.note(reservation));
    }

    @Override
    public List<NoteFromVisit> findByReservationCustomerId(Long customerId) {
        return find(Criteria.where("customerId").is(oid(Kind.USER, customerId)).and("notes.0").exists(true));
    }

    @Override
    public List<NoteFromVisit> findByDateOfCreation(LocalDate dateOfCreation) {
        return find(Criteria.where("notes.dateOfCreation")
                .gte(NoSqlValues.toDate(dateOfCreation))
                .lt(NoSqlValues.toDate(dateOfCreation.plusDays(1)))).stream()
                .filter(note -> dateOfCreation.equals(note.getDateOfCreation()))
                .toList();
    }

    private List<NoteFromVisit> find(Criteria criteria) {
        NoSqlEntityLoader loader = loader();
        return loader.documents(Kind.RESERVATION, query(criteria)).stream()
                .map(loader::note)
                .filter(Objects::nonNull)
                .sorted(NEWEST_FIRST)
                .toList();
    }
}
