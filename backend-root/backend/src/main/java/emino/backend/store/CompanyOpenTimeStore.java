package emino.backend.store;

import java.util.Optional;

import emino.backend.models.CompanyOpenTime;

public interface CompanyOpenTimeStore extends CrudStore<CompanyOpenTime, Long> {

    Optional<CompanyOpenTime> findByBranchOfficeId(Long branchOfficeId);
}
