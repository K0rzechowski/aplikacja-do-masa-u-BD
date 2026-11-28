package emino.backend.store.nosql;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

import emino.backend.models.Admin;
import emino.backend.models.Company;
import emino.backend.store.AdminStore;
import emino.backend.store.nosql.MongoIds.Kind;

/** Administratorzy to dokumenty users z role = "admin" i poddokumentem admin {companyId}. */
@Component
public class NoSqlAdminStore extends NoSqlStoreSupport implements AdminStore {

    private final NoSqlUserWriter writer;

    public NoSqlAdminStore(MongoTemplate mongo, NoSqlUserWriter writer) {
        super(mongo);
        this.writer = writer;
    }

    @Override
    public <S extends Admin> S save(S admin) {
        return writer.save(admin);
    }

    @Override
    public Optional<Admin> findById(Long id) {
        return first(find(admins().and(ID).is(oid(Kind.USER, id))));
    }

    @Override
    public List<Admin> findAll() {
        return find(admins());
    }

    @Override
    public boolean existsById(Long id) {
        return exists(Kind.USER, query(admins().and(ID).is(oid(Kind.USER, id))));
    }

    @Override
    public void delete(Admin admin) {
        deleteById(admin.getId());
    }

    @Override
    public void deleteById(Long id) {
        remove(Kind.USER, query(admins().and(ID).is(oid(Kind.USER, id))));
    }

    @Override
    public List<Admin> findByCompany(Company company) {
        return find(admins().and("admin.companyId").is(oid(Kind.COMPANY, company.getId())));
    }

    @Override
    public Optional<Admin> findByEmail(String email) {
        return first(find(new Criteria().andOperator(admins(), NoSqlUserStore.byEmail(email))));
    }

    private static Criteria admins() {
        return Criteria.where("role").is("admin");
    }

    private List<Admin> find(Criteria criteria) {
        return loader().users(sortedById(query(criteria))).stream().map(Admin.class::cast).toList();
    }
}
