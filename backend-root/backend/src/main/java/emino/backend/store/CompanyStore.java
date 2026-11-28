package emino.backend.store;

import java.util.List;
import java.util.Optional;

import emino.backend.models.Company;

public interface CompanyStore extends CrudStore<Company, Long> {

    Optional<Company> findByNameAndCity(String name, String city);

    List<Company> findByCity(String city);
}
