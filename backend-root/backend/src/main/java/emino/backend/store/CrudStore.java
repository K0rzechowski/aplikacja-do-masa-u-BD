package emino.backend.store;

import java.util.List;
import java.util.Optional;

/**
 * Podstawowe operacje wspólne dla wszystkich baz danych.
 * Sygnatury są zgodne z Spring Data, więc repozytoria JPA implementują je automatycznie.
 */
public interface CrudStore<T, ID> {

    <S extends T> S save(S entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean existsById(ID id);

    void delete(T entity);

    void deleteById(ID id);
}
