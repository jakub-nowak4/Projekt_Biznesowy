package pl.wycieczki.product.repository;

import org.springframework.stereotype.Repository;
import pl.wycieczki.product.domain.PackageId;
import pl.wycieczki.product.domain.TourPackage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Pakiety w pamięci (prototyp). Dane znikają po restarcie aplikacji. */
@Repository
public class InMemoryPackageRepository implements PackageRepository {

    private final Map<PackageId, TourPackage> store = new LinkedHashMap<>();

    @Override
    public synchronized void save(TourPackage tourPackage) {
        store.put(tourPackage.id(), tourPackage);
    }

    @Override
    public synchronized Optional<TourPackage> findById(PackageId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public synchronized List<TourPackage> findAll() {
        return new ArrayList<>(store.values());
    }
}
