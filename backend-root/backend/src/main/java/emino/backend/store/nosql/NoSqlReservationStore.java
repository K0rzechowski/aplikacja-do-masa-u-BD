package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.now;
import static emino.backend.store.nosql.NoSqlValues.statusToDb;
import static emino.backend.store.nosql.NoSqlValues.statusValues;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Reservation;
import emino.backend.models.Status;
import emino.backend.store.ReservationStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Kolekcja reservations. Rezerwacja przechowuje migawkę masażu z chwili rezerwacji
 * (massage {massageId, name, priceAtBooking}), pracownika zmiany oraz osadzone notatki i opinię.
 */
@Component
public class NoSqlReservationStore extends NoSqlStoreSupport implements ReservationStore {

    private static final Comparator<Reservation> BY_START = Comparator
            .comparing((Reservation r) -> r.getShift() == null ? null : r.getShift().getStartTime(),
                    Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Reservation::getId);

    public NoSqlReservationStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends Reservation> S save(S reservation) {
        if (reservation.getId() != null) {
            // Klient, zmiana i masaż są niezmienne po utworzeniu rezerwacji – zmienia się tylko status.
            ObjectId id = oid(Kind.RESERVATION, reservation.getId());
            Document current = findOne(Kind.RESERVATION, byId(id));
            if (current != null) {
                updateFirst(Kind.RESERVATION, byId(id), new Update()
                        .set("status", statusToDb(reservation.getStatus(), current.getString("status"))));
            }
            return reservation;
        }

        ObjectId offerId = oid(Kind.OFFER, reservation.getMassage().getId());
        Document offer = findOne(Kind.OFFER, byId(offerId));
        ObjectId shiftId = oid(Kind.SHIFT, reservation.getShift().getId());
        Document shift = findOne(Kind.SHIFT, byId(shiftId));

        ObjectId id = nextId(Kind.RESERVATION);
        Document document = new Document(ID, id)
                .append("customerId", oid(Kind.USER, reservation.getCustomer().getId()))
                .append("shiftId", shiftId)
                .append("employeeId", shift == null ? null : shift.getObjectId("employeeId"))
                .append("offerId", offerId)
                .append("massage", offer == null ? null : new Document("massageId", offer.getObjectId("massageId"))
                        .append("name", offer.getString("massageName"))
                        .append("priceAtBooking", offer.get("price")))
                .append("status", statusToDb(reservation.getStatus(), null))
                .append("createdAt", now())
                .append("notes", new ArrayList<>());
        mongo.insert(document, Kind.RESERVATION.collection());
        reservation.setId(MongoIds.toLong(id));
        return reservation;
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return Optional.ofNullable(loader().reservation(existingOid(Kind.RESERVATION, id)));
    }

    @Override
    public List<Reservation> findAll() {
        return find(new Criteria());
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.RESERVATION, id) != null;
    }

    @Override
    public void delete(Reservation reservation) {
        deleteById(reservation.getId());
    }

    /** Usunięcie rezerwacji usuwa też jej osadzone notatki i opinię. */
    @Override
    public void deleteById(Long id) {
        remove(Kind.RESERVATION, byId(oid(Kind.RESERVATION, id)));
    }

    /** Rezerwacja zmiany – aktywna w pierwszej kolejności, potem najnowsza. */
    @Override
    public Optional<Reservation> findByShiftId(Long shiftId) {
        return loader().reservations(query(Criteria.where("shiftId").is(oid(Kind.SHIFT, shiftId)))).stream()
                .min(Comparator.comparing((Reservation r) -> r.getStatus() != Status.RESERVED)
                        .thenComparing(Reservation::getId, Comparator.reverseOrder()));
    }

    /** Pracownik jest skopiowany do rezerwacji – bez sięgania do kolekcji shifts. */
    @Override
    public List<Reservation> findByShiftAssignedEmployeeId(Long employeeId) {
        return find(Criteria.where("employeeId").is(oid(Kind.USER, employeeId)));
    }

    @Override
    public List<Reservation> findByShiftBranchOfficeCompanyId(Long companyId) {
        List<ObjectId> shiftIds = mongo.find(query(Criteria.where("companyId").is(oid(Kind.COMPANY, companyId))),
                Document.class, Kind.SHIFT.collection()).stream().map(doc -> doc.getObjectId(ID)).toList();
        if (shiftIds.isEmpty()) {
            return List.of();
        }
        return find(in("shiftId", shiftIds));
    }

    @Override
    public List<Reservation> findByMassageId(Long massageForCompanyId) {
        return find(Criteria.where("offerId").is(oid(Kind.OFFER, massageForCompanyId)));
    }

    @Override
    public List<Reservation> findByCustomerId(Long customerId) {
        return find(Criteria.where("customerId").is(oid(Kind.USER, customerId)));
    }

    @Override
    public Optional<Reservation> findByStatusAndShiftId(Status status, Long shiftId) {
        if (status == null) {
            return Optional.empty();
        }
        return loader().reservations(query(Criteria.where("shiftId").is(oid(Kind.SHIFT, shiftId))
                .and("status").in(statusValues(status)))).stream()
                .max(Comparator.comparing(Reservation::getId));
    }

    private List<Reservation> find(Criteria criteria) {
        return loader().reservations(query(criteria)).stream().sorted(BY_START).toList();
    }
}
