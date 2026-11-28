package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import emino.backend.models.User;
import emino.backend.store.UserStore;

/** Zapytania do tabeli nadrzędnej users obejmują wszystkie tabele potomne (polimorfizm). */
@Component
public class OrUserStore extends OrStoreSupport implements UserStore {

    private final OrUserWriter writer;

    public OrUserStore(NamedParameterJdbcTemplate objectRelationalJdbc, OrUserWriter writer) {
        super(objectRelationalJdbc);
        this.writer = writer;
    }

    @Override
    public <S extends User> S save(S user) {
        return writer.save(user);
    }

    @Override
    public Optional<User> findById(Long id) {
        return optional(loader().user(id));
    }

    @Override
    public List<User> findAll() {
        return loader().users(" ORDER BY u.id", Map.of());
    }

    @Override
    public boolean existsById(Long id) {
        return exists("SELECT 1 FROM users WHERE id = :id", id(id));
    }

    @Override
    public void delete(User user) {
        deleteById(user.getId());
    }

    @Override
    public void deleteById(Long id) {
        writer.deleteById(id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return first(loader().users(" WHERE u.email = CAST(:email AS citext)", Map.of("email", email)));
    }
}
