package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Company;
import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;

public interface MassageForCompanyStore extends CrudStore<MassageForCompany, Long> {

    Optional<MassageForCompany> findByMassage(Massage massage);

    List<MassageForCompany> findByCompany(Company company);

    List<MassageForCompany> findByCompanyCity(String city);

    List<MassageForCompany> findByEmployeeId(Long employeeId);
}
