package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlBranchOfficeStore.BRANCH_ID;
import static emino.backend.store.nosql.NoSqlValues.embedded;
import static emino.backend.store.nosql.NoSqlValues.toDb;
import static emino.backend.store.nosql.NoSqlValues.toLocalTime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import emino.backend.models.BranchOffice;
import emino.backend.models.CompanyOpenTime;
import emino.backend.store.CompanyOpenTimeStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Godziny otwarcia to tablica openingHours [{dayOfWeek, openTime, closeTime}] osadzona w oddziale.
 * Aplikacja operuje jednym przedziałem godzin, więc zapis ustawia go dla wszystkich dni,
 * a odczyt zwraca przedział z pierwszego dnia. Identyfikator = id oddziału (jak w bazie OR).
 */
@Component
public class NoSqlCompanyOpenTimeStore extends NoSqlStoreSupport implements CompanyOpenTimeStore {

    public NoSqlCompanyOpenTimeStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    public <S extends CompanyOpenTime> S save(S openTime) {
        Long branchOfficeId = openTime.getBranchOffice().getId();
        List<Document> hours = IntStream.rangeClosed(1, 7)
                .mapToObj(day -> new Document("dayOfWeek", day)
                        .append("openTime", toDb(openTime.getOpenTime()))
                        .append("closeTime", toDb(openTime.getCloseTime())))
                .toList();
        ObjectId branchId = oid(Kind.BRANCH_OFFICE, branchOfficeId);
        updateFirst(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(branchId)),
                new Update().set("branchOffices.$.openingHours", hours));
        openTime.setId(branchOfficeId);
        return openTime;
    }

    @Override
    public Optional<CompanyOpenTime> findByBranchOfficeId(Long branchOfficeId) {
        NoSqlEntityLoader loader = loader();
        ObjectId branchId = oid(Kind.BRANCH_OFFICE, branchOfficeId);
        return Optional.ofNullable(toOpenTime(loader, loader.branchOffice(branchId), loader.branchDocument(branchId)));
    }

    @Override
    public Optional<CompanyOpenTime> findById(Long id) {
        return findByBranchOfficeId(id);
    }

    @Override
    public List<CompanyOpenTime> findAll() {
        NoSqlEntityLoader loader = loader();
        List<CompanyOpenTime> result = new ArrayList<>();
        for (BranchOffice branch : loader.branchOffices(new Query())) {
            CompanyOpenTime openTime = toOpenTime(loader, branch,
                    loader.branchDocument(MongoIds.of(Kind.BRANCH_OFFICE, branch.getId())));
            if (openTime != null) {
                result.add(openTime);
            }
        }
        result.sort(Comparator.comparing(CompanyOpenTime::getId));
        return result;
    }

    @Override
    public boolean existsById(Long id) {
        return findByBranchOfficeId(id).isPresent();
    }

    @Override
    public void delete(CompanyOpenTime openTime) {
        deleteById(openTime.getBranchOffice().getId());
    }

    @Override
    public void deleteById(Long id) {
        updateFirst(Kind.COMPANY, query(Criteria.where(BRANCH_ID).is(oid(Kind.BRANCH_OFFICE, id))),
                new Update().set("branchOffices.$.openingHours", new ArrayList<>()));
    }

    private static CompanyOpenTime toOpenTime(NoSqlEntityLoader loader, BranchOffice branch, Document branchDoc) {
        if (branch == null || branchDoc == null) {
            return null;
        }
        return embedded(branchDoc, "openingHours").stream()
                .min(Comparator.comparing(day -> day.get("dayOfWeek", Number.class).intValue()))
                .map(day -> CompanyOpenTime.builder()
                        .id(branch.getId())
                        .branchOffice(branch)
                        .openTime(toLocalTime(day.getString("openTime")))
                        .closeTime(toLocalTime(day.getString("closeTime")))
                        .build())
                .orElse(null);
    }
}
