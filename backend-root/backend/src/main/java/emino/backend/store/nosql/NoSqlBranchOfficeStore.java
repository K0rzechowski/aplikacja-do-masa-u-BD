package emino.backend.store.nosql;

import static emino.backend.store.nosql.MongoIds.toLong;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.BranchOffice;
import emino.backend.store.BranchOfficeStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Oddziały są osadzone w dokumencie firmy (companies.branchOffices) – adres to poddokument
 * {street, city, postalCode}, a sale i godziny otwarcia to tablice wewnątrz oddziału.
 */
@Component
public class NoSqlBranchOfficeStore extends NoSqlStoreSupport implements BranchOfficeStore {

    static final String BRANCH_ID = "branchOffices._id";

    public NoSqlBranchOfficeStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends BranchOffice> S save(S branchOffice) {
        ObjectId companyId = oid(Kind.COMPANY, branchOffice.getCompany().getId());
        if (branchOffice.getId() == null) {
            ObjectId id = nextEmbeddedId(Kind.BRANCH_OFFICE);
            Document branch = new Document(ID, id)
                    .append("name", branchOffice.getName())
                    .append("address", new Document("street", branchOffice.getAddress())
                            .append("city", branchOffice.getCity())
                            .append("postalCode", null))
                    .append("openingHours", new ArrayList<>())
                    .append("rooms", new ArrayList<>());
            updateFirst(Kind.COMPANY, byId(companyId), new Update().push("branchOffices", branch));
            branchOffice.setId(toLong(id));
            return branchOffice;
        }

        ObjectId id = oid(Kind.BRANCH_OFFICE, branchOffice.getId());
        Document owner = findOne(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(id)));
        if (owner == null) {
            return branchOffice;
        }
        if (owner.getObjectId(ID).equals(companyId)) {
            updateFirst(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(id)), new Update()
                    .set("branchOffices.$.name", branchOffice.getName())
                    .set("branchOffices.$.address.street", branchOffice.getAddress())
                    .set("branchOffices.$.address.city", branchOffice.getCity()));
        } else {
            // Przeniesienie oddziału do innej firmy: zdjęcie z jednego dokumentu i dodanie do drugiego
            Document branch = NoSqlValues.embedded(owner, "branchOffices").stream()
                    .filter(b -> id.equals(b.getObjectId(ID))).findFirst().orElseThrow();
            Document address = branch.get("address", Document.class);
            branch.put("name", branchOffice.getName());
            branch.put("address", new Document("street", branchOffice.getAddress())
                    .append("city", branchOffice.getCity())
                    .append("postalCode", address == null ? null : address.get("postalCode")));
            updateFirst(Kind.COMPANY, byId(owner.getObjectId(ID)), new Update().pull("branchOffices", new Document(ID, id)));
            updateFirst(Kind.COMPANY, byId(companyId), new Update().push("branchOffices", branch));
            updateMulti(Kind.SHIFT, query(Criteria.where("branchOfficeId").is(id)), new Update().set("companyId", companyId));
        }
        return branchOffice;
    }

    @Override
    public Optional<BranchOffice> findById(Long id) {
        return Optional.ofNullable(loader().branchOffice(oid(Kind.BRANCH_OFFICE, id)));
    }

    @Override
    public List<BranchOffice> findAll() {
        return loader().branchOffices(sortedById(new Query())).stream()
                .sorted(Comparator.comparing(BranchOffice::getId))
                .toList();
    }

    @Override
    public boolean existsById(Long id) {
        return exists(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(oid(Kind.BRANCH_OFFICE, id))));
    }

    @Override
    public void delete(BranchOffice branchOffice) {
        deleteById(branchOffice.getId());
    }

    /**
     * Usunięcie oddziału usuwa też zmiany jego sal (jak ON DELETE CASCADE w schemacie relacyjnym),
     * ale jest odrzucane, gdy któraś z tych zmian ma rezerwacje.
     */
    @Override
    @Transactional
    public void deleteById(Long id) {
        ObjectId branchId = oid(Kind.BRANCH_OFFICE, id);
        Document owner = findOne(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(branchId)));
        if (owner == null) {
            return;
        }
        List<ObjectId> roomIds = NoSqlValues.embedded(owner, "branchOffices").stream()
                .filter(branch -> branchId.equals(branch.getObjectId(ID)))
                .flatMap(branch -> NoSqlValues.embedded(branch, "rooms").stream())
                .map(room -> room.getObjectId(ID))
                .toList();
        List<ObjectId> shiftIds = ids(Kind.SHIFT, new Criteria().orOperator(
                Criteria.where("branchOfficeId").is(branchId), in("roomId", roomIds)));
        if (!shiftIds.isEmpty()) {
            if (exists(Kind.RESERVATION, query(in("shiftId", shiftIds)))) {
                throw new IllegalStateException("Nie można usunąć placówki, której zmiany mają rezerwacje");
            }
            remove(Kind.SHIFT, query(in(ID, shiftIds)));
        }
        updateFirst(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(branchId)),
                new Update().pull("branchOffices", new Document(ID, branchId)));
    }

    @Override
    public List<BranchOffice> findByCompanyId(Long companyId) {
        return loader().branchOffices(byId(oid(Kind.COMPANY, companyId))).stream()
                .sorted(Comparator.comparing(BranchOffice::getId))
                .toList();
    }
}
