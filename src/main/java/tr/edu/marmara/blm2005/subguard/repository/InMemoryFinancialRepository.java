package tr.edu.marmara.blm2005.subguard.repository;

import tr.edu.marmara.blm2005.subguard.exception.EntityNotFoundException;
import tr.edu.marmara.blm2005.subguard.model.FinancialRecord;

import java.util.*;

/**
 * Birim testler ve bellek içi işlemler için kullanılan Repository sınıfı.
 */
public class InMemoryFinancialRepository implements Repository<FinancialRecord, String> {
    private final Map<String, FinancialRecord> storage = new LinkedHashMap<>();

    @Override
    public FinancialRecord save(FinancialRecord entity) {
        Objects.requireNonNull(entity, "Kaydedilecek nesne boş olamaz");
        storage.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public Optional<FinancialRecord> findById(String id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public List<FinancialRecord> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public void deleteById(String id) {
        if (!storage.containsKey(id)) {
            throw new EntityNotFoundException(id);
        }
        storage.remove(id);
    }

    @Override
    public int count() {
        return storage.size();
    }
}
