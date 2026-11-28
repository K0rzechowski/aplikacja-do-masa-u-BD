package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.embedded;
import static emino.backend.store.nosql.NoSqlValues.equalsIgnoreCase;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Company;
import emino.backend.store.CompanyStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Kolekcja companies – firma razem z osadzonymi oddziałami, ich salami i godzinami otwarcia
 * (dane odczytywane wspólnie trzymane są w jednym dokumencie).
 */
@Component
public class NoSqlCompanyStore extends NoSqlStoreSupport implements CompanyStore {

    public NoSqlCompanyStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    public <S extends Company> S save(S company) {
        if (company.getId() == null) {
            ObjectId id = nextId(Kind.COMPANY);
            mongo.insert(new Document(ID, id)
                    .append("name", company.getName())
                    .append("city", company.getCity())
                    .append("branchOffices", new ArrayList<>()), Kind.COMPANY.collection());
            company.setId(MongoIds.toLong(id));
        } else {
            Update update = new Update().set("name", company.getName());
            if (company.getCity() != null) {
                update.set("city", company.getCity());
            }
            updateFirst(Kind.COMPANY, byId(oid(Kind.COMPANY, company.getId())), update);
        }
        return company;
    }

    @Override
    public Optional<Company> findById(Long id) {
        return Optional.ofNullable(loader().company(existingOid(Kind.COMPANY, id)));
    }

    @Override
    public List<Company> findAll() {
        return loader().companies(sortedById(query(new Criteria())));
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.COMPANY, id) != null;
    }

    @Override
    public void delete(Company company) {
        deleteById(company.getId());
    }

    /**
     * Usunięcie dokumentu firmy usuwa też jej osadzone oddziały, sale i godziny otwarcia oraz oferty
     * i zmiany (jak ON DELETE CASCADE w schemacie relacyjnym). Jest odrzucane, gdy firma ma
     * administratorów lub pracowników albo gdy istnieją rezerwacje jej zmian lub ofert.
     */
    @Override
    @Transactional
    public void deleteById(Long id) {
        ObjectId companyId = oid(Kind.COMPANY, id);
        Document company = findOne(Kind.COMPANY, byId(companyId));
        if (company == null) {
            return;
        }
        List<ObjectId> branchIds = embedded(company, "branchOffices").stream()
                .map(branch -> branch.getObjectId(ID)).toList();
        boolean hasStaff = exists(Kind.USER, query(new Criteria().orOperator(
                Criteria.where("admin.companyId").is(companyId),
                Criteria.where("employee.companyId").is(companyId),
                in("employee.branchOfficeId", branchIds))));
        if (hasStaff) {
            throw new IllegalStateException("Nie można usunąć firmy, która ma administratorów lub pracowników");
        }
        List<ObjectId> shiftIds = ids(Kind.SHIFT, Criteria.where("companyId").is(companyId));
        List<ObjectId> offerIds = ids(Kind.OFFER, Criteria.where("companyId").is(companyId));
        if (exists(Kind.RESERVATION, query(new Criteria().orOperator(
                in("shiftId", shiftIds), in("offerId", offerIds))))) {
            throw new IllegalStateException("Nie można usunąć firmy, której zmiany lub oferty mają rezerwacje");
        }
        remove(Kind.SHIFT, query(in(ID, shiftIds)));
        remove(Kind.OFFER, query(in(ID, offerIds)));
        remove(Kind.COMPANY, byId(companyId));
    }

    @Override
    public Optional<Company> findByNameAndCity(String name, String city) {
        return first(loader().companies(sortedById(query(
                new Criteria().andOperator(Criteria.where("name").is(name), inCity(city)))).limit(1)));
    }

    @Override
    public List<Company> findByCity(String city) {
        return loader().companies(sortedById(query(inCity(city))));
    }

    /** Firma z danego miasta: siedziba lub którykolwiek z osadzonych oddziałów. */
    static Criteria inCity(String city) {
        return new Criteria().orOperator(
                Criteria.where("city").regex(equalsIgnoreCase(city)),
                Criteria.where("branchOffices.address.city").regex(equalsIgnoreCase(city)));
    }
}
