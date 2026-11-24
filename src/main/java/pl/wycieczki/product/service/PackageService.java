package pl.wycieczki.product.service;

import org.springframework.stereotype.Service;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.BusinessRuleException;
import pl.wycieczki.product.domain.ComponentGroup;
import pl.wycieczki.product.domain.PackageId;
import pl.wycieczki.product.domain.TourPackage;
import pl.wycieczki.product.domain.TripSnapshot;
import pl.wycieczki.product.domain.VisitorGroup;
import pl.wycieczki.product.repository.PackageRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Pakiety wycieczek: tworzenie, wyszukiwanie i zakup.
 * Zakup pakietu korzysta z tej samej logiki co zwykła wycieczka (CatalogService.buyTrip),
 * dochodzą tylko reguły grup składników i rabat.
 */
@Service
public class PackageService {

    private final PackageRepository repository;
    private final CatalogService catalog;

    public PackageService(PackageRepository repository, CatalogService catalog) {
        this.repository = repository;
        this.catalog = catalog;
    }

    public List<TourPackage> findAll() {
        return repository.findAll();
    }

    public TourPackage get(PackageId id) {
        return repository.findById(id).orElseThrow(() -> new PackageNotFoundException(id));
    }

    /**
     * Nowy pakiet. Wszystkie atrakcje muszą istnieć, a pakiet musi dać się kupić
     * przy obecnych relacjach (np. opcja "kolacja" wymaga, by kopalnia też była w pakiecie).
     */
    public TourPackage create(String name, BigDecimal discountPercent, List<ComponentGroup> groups) {
        TourPackage tourPackage = new TourPackage(name, discountPercent, groups);
        for (AttractionId id : tourPackage.attractionIds()) {
            catalog.get(id);
        }
        BusinessRuleException.throwIfAny(tourPackage.consistencyProblems(catalog.relationGraph(), catalog::nameOf));
        repository.save(tourPackage);
        return tourPackage;
    }

    public TripSnapshot buy(PackageId id, List<ItemOrder> orders, VisitorGroup group, LocalDate purchaseDate) {
        return catalog.buyTrip(orders, group, purchaseDate, get(id));
    }
}
