package emino.backend.store.objectrelational;

import static emino.backend.store.objectrelational.OrEntityLoader.toDb;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Shift;
import emino.backend.store.ShiftStore;

/**
 * Czas zmiany to zakres tstzrange [start, end). Nakładanie się zmian w pokoju i u pracownika
 * blokują ograniczenia EXCLUDE, a godziny otwarcia sprawdza wyzwalacz shift_validate.
 * Placówka zmiany wynika z pokoju (widok shift_details).
 */
@Component
public class OrShiftStore extends OrStoreSupport implements ShiftStore {

    private static final String DURING = "tstzrange(CAST(:start AS timestamptz), CAST(:end AS timestamptz), '[)')";

    public OrShiftStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Shift> S save(S shift) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", shift.getId())
                .addValue("roomId", shift.getRoom().getId())
                .addValue("employeeId", shift.getAssignedEmployee() != null ? shift.getAssignedEmployee().getId() : null)
                .addValue("start", toDb(shift.getStartTime()))
                .addValue("end", toDb(shift.getEndTime()));
        if (shift.getId() == null) {
            shift.setId(insertReturningId("INSERT INTO shift (room_id, assigned_employee_id, during)"
                    + " VALUES (:roomId, CAST(:employeeId AS bigint), " + DURING + ") RETURNING id", params));
        } else {
            update("UPDATE shift SET room_id = :roomId, assigned_employee_id = CAST(:employeeId AS bigint),"
                    + " during = " + DURING + " WHERE id = :id", params);
        }
        if (shift.getRoom().getBranchOffice() != null) {
            shift.setBranchOffice(shift.getRoom().getBranchOffice());
        }
        return shift;
    }

    @Override
    @Transactional
    public <S extends Shift> List<S> saveAll(Iterable<S> shifts) {
        List<S> saved = new ArrayList<>();
        for (S shift : shifts) {
            saved.add(save(shift));
        }
        return saved;
    }

    @Override
    public Optional<Shift> findById(Long id) {
        return optional(loader().shift(id));
    }

    @Override
    public List<Shift> findAll() {
        return loader().shifts(" ORDER BY s.start_time, s.room_id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM shift WHERE id = :id", id(id));
    }

    @Override
    public void delete(Shift shift) {
        deleteById(shift.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM shift WHERE id = :id", id(id));
    }

    @Override
    public List<Shift> findByBranchOfficeIdAndStartTimeBetween(Long branchOfficeId, LocalDateTime startTime,
            LocalDateTime endTime) {
        return between("s.branch_office_id = :ownerId", branchOfficeId, startTime, endTime);
    }

    @Override
    public List<Shift> findByBranchOfficeCompanyIdAndStartTimeBetween(Long companyId, LocalDateTime startTime,
            LocalDateTime endTime) {
        return between("s.company_id = :ownerId", companyId, startTime, endTime);
    }

    @Override
    public List<Shift> findByAssignedEmployeeIdAndStartTimeBetween(Long employeeId, LocalDateTime startTime,
            LocalDateTime endTime) {
        return between("s.assigned_employee_id = :ownerId", employeeId, startTime, endTime);
    }

    /** Czy pracownik ma zmianę nachodzącą na podany przedział – operator nakładania zakresów &&. */
    @Override
    public boolean existsByAssignedEmployeeIdAndStartTimeLessThanAndEndTimeGreaterThan(Long employeeId,
            LocalDateTime endTime, LocalDateTime startTime) {
        return exists("SELECT 1 FROM shift WHERE assigned_employee_id = :employeeId AND during && " + DURING,
                Map.of("employeeId", employeeId, "start", toDb(startTime), "end", toDb(endTime)));
    }

    @Override
    public boolean existsByRoomIdAndStartTime(Long roomId, LocalDateTime startTime) {
        return exists("SELECT 1 FROM shift WHERE room_id = :roomId AND lower(during) = CAST(:start AS timestamptz)",
                Map.of("roomId", roomId, "start", toDb(startTime)));
    }

    private List<Shift> between(String condition, Long ownerId, LocalDateTime startTime, LocalDateTime endTime) {
        return loader().shifts(" WHERE " + condition
                + " AND s.start_time BETWEEN CAST(:start AS timestamptz) AND CAST(:end AS timestamptz)"
                + " ORDER BY s.start_time, s.room_id",
                Map.of("ownerId", ownerId, "start", toDb(startTime), "end", toDb(endTime)));
    }
}
