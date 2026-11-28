package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.Admin;
import emino.backend.models.Company;
import emino.backend.store.AdminStore;

@Component
public class OrAdminStore extends OrStoreSupport implements AdminStore {

    private static final String ADMINS = " WHERE u.role = 'ADMIN'";

    private final OrUserWriter writer;

    public OrAdminStore(NamedParameterJdbcTemplate objectRelationalJdbc, OrUserWriter writer) {
        super(objectRelationalJdbc);
        this.writer = writer;
    }

    @Override
    public <S extends Admin> S save(S admin) {
        return writer.save(admin);
    }

    @Override
    public Optional<Admin> findById(Long id) {
        return first(find(ADMINS + " AND u.id = :id", id(id)));
    }

    @Override
    public List<Admin> findAll() {
        return find(ADMINS + " ORDER BY u.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM admin WHERE id = :id", id(id));
    }

    @Override
    public void delete(Admin admin) {
        deleteById(admin.getId());
    }

    @Override
    public void deleteById(Long id) {
        update("DELETE FROM admin WHERE id = :id", id(id));
    }

    @Override
    public List<Admin> findByCompany(Company company) {
        return find(ADMINS + " AND u.company_id = :companyId ORDER BY u.id", Map.of("companyId", company.getId()));
    }

    @Override
    public Optional<Admin> findByEmail(String email) {
        return first(find(ADMINS + " AND u.email = CAST(:email AS citext)", Map.of("email", email)));
    }

    private List<Admin> find(String where, Map<String, ?> params) {
        return loader().users(where, params).stream().map(Admin.class::cast).toList();
    }
}
