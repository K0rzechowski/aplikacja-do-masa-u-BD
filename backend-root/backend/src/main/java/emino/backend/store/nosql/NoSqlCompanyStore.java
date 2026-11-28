package emino.backend.store.nosql;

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

    /** Usunięcie dokumentu firmy usuwa też jej osadzone oddziały, sale i godziny otwarcia. */
    @Override
    public void deleteById(Long id) {
        remove(Kind.COMPANY, byId(oid(Kind.COMPANY, id)));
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
