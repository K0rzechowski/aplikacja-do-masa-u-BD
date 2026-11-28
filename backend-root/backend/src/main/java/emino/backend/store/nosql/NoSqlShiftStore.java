package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.toDate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Employee;
import emino.backend.models.Shift;
import emino.backend.store.ShiftStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Kolekcja shifts. Dokument zmiany przechowuje kopię danych potrzebnych przy wyszukiwaniu
 * (companyId, branchOfficeId, employeeName), żeby harmonogram firmy/oddziału/pracownika był
 * jednym zapytaniem bez łączenia kolekcji.
 */
@Component
public class NoSqlShiftStore extends NoSqlStoreSupport implements ShiftStore {

    private static final Sort BY_START = Sort.by("startTime", "roomId");

    public NoSqlShiftStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends Shift> S save(S shift) {
        ObjectId roomId = oid(Kind.ROOM, shift.getRoom().getId());
        // Oddział i firma wynikają z sali (osadzonej w dokumencie firmy)
        Document company = findOne(Kind.COMPANY, query(Criteria.where("branchOffices.rooms._id").is(roomId)));
        ObjectId branchId = company == null ? null : NoSqlValues.embedded(company, "branchOffices").stream()
                .filter(branch -> NoSqlValues.embedded(branch, "rooms").stream()
                        .anyMatch(room -> roomId.equals(room.getObjectId(ID))))
                .map(branch -> branch.getObjectId(ID))
                .findFirst().orElse(null);

        Employee employee = shift.getAssignedEmployee();
        ObjectId employeeId = employee == null ? null : oid(Kind.USER, employee.getId());

        Update update = new Update()
                .set("employeeId", employeeId)
                .set("employeeName", employeeName(employee, employeeId))
                .set("companyId", company == null ? null : company.getObjectId(ID))
                .set("branchOfficeId", branchId)
                .set("roomId", roomId)
                .set("startTime", toDate(shift.getStartTime()))
                .set("endTime", toDate(shift.getEndTime()));

        boolean isNew = shift.getId() == null;
        ObjectId id = isNew ? nextId(Kind.SHIFT) : oid(Kind.SHIFT, shift.getId());
        mongo.upsert(byId(id), update, Kind.SHIFT.collection());
        if (!isNew) {
            // Pracownik jest skopiowany do rezerwacji tej zmiany (reservations.employeeId)
            updateMulti(Kind.RESERVATION, query(Criteria.where("shiftId").is(id)),
                    new Update().set("employeeId", employeeId));
        }
        shift.setId(MongoIds.toLong(id));
        if (shift.getRoom().getBranchOffice() != null) {
            shift.setBranchOffice(shift.getRoom().getBranchOffice());
        }
        return shift;
    }

    private String employeeName(Employee employee, ObjectId employeeId) {
        if (employee == null) {
            return null;
        }
        if (employee.getName() != null) {
            return employee.getName() + " " + employee.getSurname();
        }
        Document user = findOne(Kind.USER, byId(employeeId));
        return user == null ? null : user.getString("name") + " " + user.getString("surname");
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
        return Optional.ofNullable(loader().shift(existingOid(Kind.SHIFT, id)));
    }

    @Override
    public List<Shift> findAll() {
        return loader().shifts(new Query().with(BY_START));
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.SHIFT, id) != null;
    }

    @Override
    public void delete(Shift shift) {
        deleteById(shift.getId());
    }

    @Override
    public void deleteById(Long id) {
        remove(Kind.SHIFT, byId(oid(Kind.SHIFT, id)));
    }

    @Override
    public List<Shift> findByBranchOfficeIdAndStartTimeBetween(Long branchOfficeId, LocalDateTime startTime,
            LocalDateTime endTime) {
        return between("branchOfficeId", oid(Kind.BRANCH_OFFICE, branchOfficeId), startTime, endTime);
    }

    @Override
    public List<Shift> findByBranchOfficeCompanyIdAndStartTimeBetween(Long companyId, LocalDateTime startTime,
            LocalDateTime endTime) {
        return between("companyId", oid(Kind.COMPANY, companyId), startTime, endTime);
    }

    @Override
    public List<Shift> findByAssignedEmployeeIdAndStartTimeBetween(Long employeeId, LocalDateTime startTime,
            LocalDateTime endTime) {
        return between("employeeId", oid(Kind.USER, employeeId), startTime, endTime);
    }

    /** Czy pracownik ma zmianę nachodzącą na przedział [startTime, endTime). */
    @Override
    public boolean existsByAssignedEmployeeIdAndStartTimeLessThanAndEndTimeGreaterThan(Long employeeId,
            LocalDateTime endTime, LocalDateTime startTime) {
        return exists(Kind.SHIFT, query(Criteria.where("employeeId").is(oid(Kind.USER, employeeId))
                .and("startTime").lt(toDate(endTime))
                .and("endTime").gt(toDate(startTime))));
    }

    @Override
    public boolean existsByRoomIdAndStartTime(Long roomId, LocalDateTime startTime) {
        return exists(Kind.SHIFT, query(Criteria.where("roomId").is(oid(Kind.ROOM, roomId))
                .and("startTime").is(toDate(startTime))));
    }

    private List<Shift> between(String field, ObjectId ownerId, LocalDateTime startTime, LocalDateTime endTime) {
        return loader().shifts(query(Criteria.where(field).is(ownerId)
                .and("startTime").gte(toDate(startTime)).lte(toDate(endTime))).with(BY_START));
    }
}
