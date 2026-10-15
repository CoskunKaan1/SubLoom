package tr.edu.marmara.blm2005.subguard.repository;

import java.util.List;
import java.util.Optional;

/**
 * Generics (Jenerik Yapılar) kullanılan temel CRUD veri erişim arayüzü.
 */
public interface Repository<T, ID> {
    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    void deleteById(ID id);

    int count();
}
