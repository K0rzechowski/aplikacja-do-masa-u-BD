package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Room;

public interface RoomStore extends CrudStore<Room, Long> {

    Optional<Room> findByBranchOfficeIdAndRoomNumber(Long branchOfficeId, String roomNumber);

    List<Room> findByBranchOfficeId(Long branchOfficeId);
}
