package emino.backend.repositories;

import emino.backend.store.BranchOfficeStore;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import emino.backend.models.BranchOffice;

public interface BranchOfficeRepository extends JpaRepository<BranchOffice, Long>, BranchOfficeStore {
    List<BranchOffice> findByCompanyId(Long companyId);
}
