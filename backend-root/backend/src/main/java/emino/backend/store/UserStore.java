package emino.backend.store;

import java.util.Optional;

import emino.backend.models.User;

/** Wszyscy użytkownicy (klienci, pracownicy, administratorzy) – wyniki są polimorficzne. */
public interface UserStore extends CrudStore<User, Long> {

    Optional<User> findByEmail(String email);
}
