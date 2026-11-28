package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Room;
import emino.backend.store.RoomStore;

@Component
public class OrRoomStore extends OrStoreSupport implements RoomStore {

    public OrRoomStore(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Override
    public <S extends Room> S save(S room) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", room.getId())
                .addValue("branchOfficeId", room.getBranchOffice().getId())
                .addValue("roomNumber", room.getRoomNumber());
        if (room.getId() == null) {
            room.setId(insertReturningId(
                    "INSERT INTO room (branch_office_id, room_number) VALUES (:branchOfficeId, :roomNumber) RETURNING id",
                    params));
        } else {
            update("UPDATE room SET branch_office_id = :branchOfficeId, room_number = :roomNumber WHERE id = :id", params);
        }
        return room;
    }

    @Override
    public Optional<Room> findById(Long id) {
        return optional(loader().room(id));
    }

    @Override
    public List<Room> findAll() {
        return loader().rooms(" ORDER BY r.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM room WHERE id = :id", id(id));
    }

    @Override
    public void delete(Room room) {
        deleteById(room.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM room WHERE id = :id", id(id));
    }

    @Override
    public Optional<Room> findByBranchOfficeIdAndRoomNumber(Long branchOfficeId, String roomNumber) {
        return first(loader().rooms(" WHERE r.branch_office_id = :branchOfficeId AND r.room_number = :roomNumber",
                Map.of("branchOfficeId", branchOfficeId, "roomNumber", roomNumber)));
    }

    @Override
    public List<Room> findByBranchOfficeId(Long branchOfficeId) {
        return loader().rooms(" WHERE r.branch_office_id = :branchOfficeId ORDER BY r.id",
                Map.of("branchOfficeId", branchOfficeId));
    }
}
