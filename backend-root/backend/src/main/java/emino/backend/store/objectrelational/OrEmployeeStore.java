package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Company;
import emino.backend.models.Employee;
import emino.backend.store.EmployeeStore;

/** Pracownik nie ma company_id – firma wynika z jego placówki (widok user_account). */
@Component
public class OrEmployeeStore extends OrStoreSupport implements EmployeeStore {

    private static final String EMPLOYEES = " WHERE u.role = 'EMPLOYEE'";

    private final OrUserWriter writer;

    public OrEmployeeStore(NamedParameterJdbcTemplate objectRelationalJdbc, OrUserWriter writer) {
        super(objectRelationalJdbc);
        this.writer = writer;
    }

    @Override
    public <S extends Employee> S save(S employee) {
        return writer.save(employee);
    }

    @Override
    public Optional<Employee> findById(Long id) {
        return first(find(EMPLOYEES + " AND u.id = :id", id(id)));
    }

    @Override
    public List<Employee> findAll() {
        return find(EMPLOYEES + " ORDER BY u.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM employee WHERE id = :id", id(id));
    }

    @Override
    public void delete(Employee employee) {
        deleteById(employee.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM employee WHERE id = :id", id(id));
    }

    @Override
    public List<Employee> findByCompany(Company company) {
        return find(EMPLOYEES + " AND u.company_id = :companyId ORDER BY u.id", Map.of("companyId", company.getId()));
    }

    @Override
    public boolean existsByBranchOfficeId(Long branchOfficeId) {
        return exists("SELECT 1 FROM employee WHERE branch_office_id = :branchOfficeId",
                Map.of("branchOfficeId", branchOfficeId));
    }

    @Override
    public Optional<Employee> findByEmail(String email) {
        return first(find(EMPLOYEES + " AND u.email = CAST(:email AS citext)", Map.of("email", email)));
    }

    @Override
    public List<Employee> findByMassageId(Long massageId) {
        return find(EMPLOYEES + " AND u.id IN (SELECT h.employee_id FROM handled_massage h"
                + " WHERE h.massage_for_company_id = :massageId) ORDER BY u.id", Map.of("massageId", massageId));
    }

    private List<Employee> find(String where, Map<String, ?> params) {
        return loader().users(where, params).stream().map(Employee.class::cast).toList();
    }
}
