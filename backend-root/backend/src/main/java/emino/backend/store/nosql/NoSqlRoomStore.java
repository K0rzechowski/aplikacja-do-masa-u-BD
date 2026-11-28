package emino.backend.store.nosql;

import static emino.backend.store.nosql.MongoIds.toLong;
import static emino.backend.store.nosql.NoSqlBranchOfficeStore.BRANCH_ID;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Room;
import emino.backend.store.RoomStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Sale są osadzone dwa poziomy niżej: companies.branchOffices.rooms. Zmiany wewnątrz
 * zagnieżdżonych tablic wykonują operatory z filtrami tablic ($[branch], $[room]).
 */
@Component
public class NoSqlRoomStore extends NoSqlStoreSupport implements RoomStore {

    private static final String ROOM_ID = "branchOffices.rooms._id";

    public NoSqlRoomStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends Room> S save(S room) {
        ObjectId branchId = oid(Kind.BRANCH_OFFICE, room.getBranchOffice().getId());
        if (room.getId() != null) {
            ObjectId id = oid(Kind.ROOM, room.getId());
            Query inBranch = query(Criteria.where("branchOffices").elemMatch(
                    Criteria.where(ID).is(branchId).and("rooms._id").is(id)));
            if (exists(Kind.COMPANY, inBranch)) {
                updateFirst(Kind.COMPANY, inBranch, new Update()
                        .set("branchOffices.$[branch].rooms.$[room].roomNumber", room.getRoomNumber())
                        .filterArray(Criteria.where("branch._id").is(branchId))
                        .filterArray(Criteria.where("room._id").is(id)));
                return room;
            }
            // Sala przeniesiona do innego oddziału – jej zmiany niosą kopię oddziału i firmy
            deleteById(room.getId());
            pushRoom(branchId, id, room.getRoomNumber());
            Document newOwner = findOne(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(branchId)));
            updateMulti(Kind.SHIFT, query(Criteria.where("roomId").is(id)), new Update()
                    .set("branchOfficeId", branchId)
                    .set("companyId", newOwner == null ? null : newOwner.getObjectId(ID)));
            return room;
        }
        ObjectId id = nextEmbeddedId(Kind.ROOM);
        pushRoom(branchId, id, room.getRoomNumber());
        room.setId(toLong(id));
        return room;
    }

    private void pushRoom(ObjectId branchId, ObjectId roomId, String roomNumber) {
        updateFirst(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(branchId)), new Update()
                .push("branchOffices.$.rooms", new Document(ID, roomId).append("roomNumber", roomNumber)));
    }

    @Override
    public Optional<Room> findById(Long id) {
        return Optional.ofNullable(loader().room(oid(Kind.ROOM, id)));
    }

    @Override
    public List<Room> findAll() {
        return sorted(loader().rooms(new Query()));
    }

    @Override
    public boolean existsById(Long id) {
        return exists(Kind.COMPANY, query(Criteria.where(ROOM_ID).is(oid(Kind.ROOM, id))));
    }

    @Override
    public void delete(Room room) {
        deleteById(room.getId());
    }

    @Override
    public void deleteById(Long id) {
        ObjectId roomId = oid(Kind.ROOM, id);
        updateFirst(Kind.COMPANY, query(Criteria.where(ROOM_ID).is(roomId)),
                new Update().pull("branchOffices.$[].rooms", new Document(ID, roomId)));
    }

    @Override
    public Optional<Room> findByBranchOfficeIdAndRoomNumber(Long branchOfficeId, String roomNumber) {
        return findByBranchOfficeId(branchOfficeId).stream()
                .filter(room -> Objects.equals(room.getRoomNumber(), roomNumber))
                .findFirst();
    }

    @Override
    public List<Room> findByBranchOfficeId(Long branchOfficeId) {
        ObjectId branchId = oid(Kind.BRANCH_OFFICE, branchOfficeId);
        return sorted(loader().rooms(query(Criteria.where(BRANCH_ID).is(branchId))).stream()
                .filter(room -> room.getBranchOffice().getId().equals(branchOfficeId))
                .toList());
    }

    private static List<Room> sorted(List<Room> rooms) {
        return rooms.stream().sorted(Comparator.comparing(Room::getId)).toList();
    }
}
