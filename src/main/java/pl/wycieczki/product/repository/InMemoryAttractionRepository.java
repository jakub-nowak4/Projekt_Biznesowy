package pl.wycieczki.product.repository;

import org.springframework.stereotype.Repository;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repozytorium w pamięci zamiast bazy danych (prototyp). Dane znikają po restarcie aplikacji. */
@Repository
public class InMemoryAttractionRepository implements AttractionRepository {

    private final Map<AttractionId, Attraction> store = new LinkedHashMap<>();

    @Override
    public synchronized void save(Attraction attraction) {
        store.put(attraction.id(), attraction);
    }

    @Override
    public synchronized Optional<Attraction> findById(AttractionId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public synchronized List<Attraction> findAll() {
        return new ArrayList<>(store.values());
    }
}
