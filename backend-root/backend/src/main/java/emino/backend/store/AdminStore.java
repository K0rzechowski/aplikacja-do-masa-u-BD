package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Admin;
import emino.backend.models.Company;

public interface AdminStore extends CrudStore<Admin, Long> {

    List<Admin> findByCompany(Company company);

    Optional<Admin> findByEmail(String email);
}
