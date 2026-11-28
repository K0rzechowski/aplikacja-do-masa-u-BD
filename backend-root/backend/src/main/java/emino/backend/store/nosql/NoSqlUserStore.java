package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.equalsIgnoreCase;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

import emino.backend.models.User;
import emino.backend.store.UserStore;
import emino.backend.store.nosql.MongoIds.Kind;

/** Jedna kolekcja users dla wszystkich ról – wyniki są polimorficzne (pole role). */
@Component
public class NoSqlUserStore extends NoSqlStoreSupport implements UserStore {

    private final NoSqlUserWriter writer;

    public NoSqlUserStore(MongoTemplate mongo, NoSqlUserWriter writer) {
        super(mongo);
        this.writer = writer;
    }

    @Override
    public <S extends User> S save(S user) {
        return writer.save(user);
    }

    @Override
    public Optional<User> findById(Long id) {
        return Optional.ofNullable(loader().user(existingOid(Kind.USER, id)));
    }

    @Override
    public List<User> findAll() {
        return loader().users(sortedById(query(new Criteria())));
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.USER, id) != null;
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
        return first(loader().users(query(byEmail(email)).limit(1)));
    }

    static Criteria byEmail(String email) {
        return Criteria.where("email").regex(equalsIgnoreCase(email));
    }
}
