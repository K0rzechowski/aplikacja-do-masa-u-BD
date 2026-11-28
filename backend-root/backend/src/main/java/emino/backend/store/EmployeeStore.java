package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Company;
import emino.backend.models.Employee;

public interface EmployeeStore extends CrudStore<Employee, Long> {

    List<Employee> findByCompany(Company company);

    Optional<Employee> findByEmail(String email);

    /** Czy do danej placówki (branch_office.id) jest przypisany jakikolwiek pracownik. */
    boolean existsByBranchOfficeId(Long branchOfficeId);

    /** Pracownicy uprawnieni do danego masażu z oferty firmy (massage_for_company.id). */
    List<Employee> findByMassageId(Long massageId);
}
