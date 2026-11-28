package emino.backend.store.nosql;

import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Company;
import emino.backend.models.Employee;
import emino.backend.store.EmployeeStore;
import emino.backend.store.nosql.MongoIds.Kind;

/** Pracownicy to dokumenty users z role = "employee" i poddokumentem employee. */
@Component
public class NoSqlEmployeeStore extends NoSqlStoreSupport implements EmployeeStore {

    private final NoSqlUserWriter writer;

    public NoSqlEmployeeStore(MongoTemplate mongo, NoSqlUserWriter writer) {
        super(mongo);
        this.writer = writer;
    }

    @Override
    public <S extends Employee> S save(S employee) {
        return writer.save(employee);
    }

    @Override
    public Optional<Employee> findById(Long id) {
        return first(find(employees().and(ID).is(oid(Kind.USER, id))));
    }

    @Override
    public List<Employee> findAll() {
        return find(employees());
    }

    @Override
    public boolean existsById(Long id) {
        return exists(Kind.USER, query(employees().and(ID).is(oid(Kind.USER, id))));
    }

    @Override
    public void delete(Employee employee) {
        deleteById(employee.getId());
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        ObjectId employeeId = oid(Kind.USER, id);
        if (employeeId == null) {
            return;
        }
        writer.detachEmployee(employeeId);
        remove(Kind.USER, query(employees().and(ID).is(employeeId)));
    }

    @Override
    public List<Employee> findByCompany(Company company) {
        return find(employees().and("employee.companyId").is(oid(Kind.COMPANY, company.getId())));
    }

    @Override
    public boolean existsByBranchOfficeId(Long branchOfficeId) {
        return exists(Kind.USER, query(employees().and("employee.branchOfficeId").is(oid(Kind.BRANCH_OFFICE, branchOfficeId))));
    }

    @Override
    public Optional<Employee> findByEmail(String email) {
        return first(find(new Criteria().andOperator(employees(), NoSqlUserStore.byEmail(email))));
    }

    /** Uprawnienia są tablicą – zapytanie o element tablicy handledOfferIds. */
    @Override
    public List<Employee> findByMassageId(Long massageId) {
        return find(employees().and("employee.handledOfferIds").is(oid(Kind.OFFER, massageId)));
    }

    private static Criteria employees() {
        return Criteria.where("role").is("employee");
    }

    private List<Employee> find(Criteria criteria) {
        return loader().users(sortedById(query(criteria))).stream().map(Employee.class::cast).toList();
    }
}
