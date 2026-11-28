package emino.backend.repositories;

import emino.backend.store.UserStore;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import emino.backend.models.User;

public interface UserRepository extends JpaRepository<User, Long>, UserStore {
    
    Optional<User> findByEmail(String email);
    Boolean existsByEmail(String email);
}