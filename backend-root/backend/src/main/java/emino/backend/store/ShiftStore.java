package emino.backend.store;

import java.time.LocalDateTime;
import java.util.List;

import emino.backend.models.Shift;

public interface ShiftStore extends CrudStore<Shift, Long> {

    <S extends Shift> List<S> saveAll(Iterable<S> shifts);

    List<Shift> findByBranchOfficeIdAndStartTimeBetween(Long branchOfficeId, LocalDateTime startTime, LocalDateTime endTime);

    List<Shift> findByBranchOfficeCompanyIdAndStartTimeBetween(Long companyId, LocalDateTime startTime, LocalDateTime endTime);

    List<Shift> findByAssignedEmployeeIdAndStartTimeBetween(Long employeeId, LocalDateTime startTime, LocalDateTime endTime);

    boolean existsByAssignedEmployeeIdAndStartTimeLessThanAndEndTimeGreaterThan(Long employeeId, LocalDateTime endTime, LocalDateTime startTime);

    boolean existsByRoomIdAndStartTime(Long roomId, LocalDateTime startTime);
}
