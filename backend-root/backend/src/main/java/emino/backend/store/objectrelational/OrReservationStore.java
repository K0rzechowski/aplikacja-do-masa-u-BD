package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Reservation;
import emino.backend.models.Status;
import emino.backend.store.ReservationStore;

/**
 * Status to typ wyliczeniowy reservation_status. Pracownika i cenę w chwili rezerwacji
 * uzupełnia wyzwalacz reservation_prepare, a klucze złożone pilnują, że zmiana należy do
 * pracownika i że ma on uprawnienia do masażu.
 */
@Component
public class OrReservationStore extends OrStoreSupport implements ReservationStore {

    private static final String ACTIVE_FIRST = " ORDER BY (r.status = 'reserved') DESC, r.id DESC LIMIT 1";
    private static final String BY_START = " ORDER BY (SELECT lower(s.during) FROM shift s WHERE s.id = r.shift_id), r.id";

    public OrReservationStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Reservation> S save(S reservation) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", reservation.getId())
                .addValue("customerId", reservation.getCustomer().getId())
                .addValue("shiftId", reservation.getShift().getId())
                .addValue("massageId", reservation.getMassage().getId())
                .addValue("status", toDb(reservation.getStatus()));
        if (reservation.getId() == null) {
            reservation.setId(insertReturningId("""
                    INSERT INTO reservation (customer_id, shift_id, massage_for_company_id, status)
                    VALUES (:customerId, :shiftId, :massageId, CAST(:status AS reservation_status))
                    RETURNING id""", params));
        } else {
            // Klient, zmiana i masaż są niezmienne po utworzeniu rezerwacji – zmienia się tylko status.
            update("UPDATE reservation SET status = CAST(:status AS reservation_status) WHERE id = :id", params);
        }
        return reservation;
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return optional(loader().reservation(id));
    }

    @Override
    public List<Reservation> findAll() {
        return loader().reservations(BY_START, Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM reservation WHERE id = :id", id(id));
    }

    @Override
    public void delete(Reservation reservation) {
        deleteById(reservation.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM reservation WHERE id = :id", id(id));
    }

    @Override
    public Optional<Reservation> findByShiftId(Long shiftId) {
        return first(loader().reservations(" WHERE r.shift_id = :shiftId" + ACTIVE_FIRST, Map.of("shiftId", shiftId)));
    }

    @Override
    public List<Reservation> findByShiftAssignedEmployeeId(Long employeeId) {
        return loader().reservations(" WHERE r.shift_id IN (SELECT s.id FROM shift s"
                + " WHERE s.assigned_employee_id = :employeeId)" + BY_START, Map.of("employeeId", employeeId));
    }

    @Override
    public List<Reservation> findByShiftBranchOfficeCompanyId(Long companyId) {
        return loader().reservations(" WHERE r.shift_id IN (SELECT s.id FROM shift_details s"
                + " WHERE s.company_id = :companyId)" + BY_START, Map.of("companyId", companyId));
    }

    @Override
    public List<Reservation> findByMassageId(Long massageForCompanyId) {
        return loader().reservations(" WHERE r.massage_for_company_id = :massageId" + BY_START,
                Map.of("massageId", massageForCompanyId));
    }

    @Override
    public List<Reservation> findByCustomerId(Long customerId) {
        return loader().reservations(" WHERE r.customer_id = :customerId" + BY_START, Map.of("customerId", customerId));
    }

    @Override
    public Optional<Reservation> findByStatusAndShiftId(Status status, Long shiftId) {
        if (status == null) {
            return Optional.empty();
        }
        return first(loader().reservations(
                " WHERE r.shift_id = :shiftId AND r.status = CAST(:status AS reservation_status) ORDER BY r.id DESC LIMIT 1",
                Map.of("shiftId", shiftId, "status", toDb(status))));
    }

    private static String toDb(Status status) {
        return status == null ? null : status.name().toLowerCase();
    }
}
