package emino.backend.store;

import java.util.List;

import emino.backend.models.BranchOffice;

public interface BranchOfficeStore extends CrudStore<BranchOffice, Long> {

    List<BranchOffice> findByCompanyId(Long companyId);
}
