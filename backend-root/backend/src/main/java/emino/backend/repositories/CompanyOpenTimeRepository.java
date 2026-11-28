package emino.backend.repositories;

import emino.backend.store.CompanyOpenTimeStore;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import emino.backend.models.CompanyOpenTime;

public interface CompanyOpenTimeRepository extends JpaRepository<CompanyOpenTime, Long>, CompanyOpenTimeStore {
    Optional<CompanyOpenTime> findByBranchOfficeId(Long branchOfficeId);
}
