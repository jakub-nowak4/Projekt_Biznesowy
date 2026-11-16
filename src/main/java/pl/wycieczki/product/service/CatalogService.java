package pl.wycieczki.product.service;

import org.springframework.stereotype.Service;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.SalesPeriod;
import pl.wycieczki.product.domain.Snapshot;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.repository.AttractionRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * [Archetyp: ProductCatalog] Katalog atrakcji: jedyne wejście do modułu Product.
 * Każda operacja: wczytaj atrakcję -> wywołaj metodę domeny -> zapisz.
 * Reguły biznesowe są w klasie Attraction, nie tutaj.
 */
@Service
public class CatalogService {

    private final AttractionRepository repository;
    private final Clock clock;

    public CatalogService(AttractionRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- odczyt

    public List<Attraction> findAll() {
        return repository.findAll();
    }

    public List<Attraction> findSellableOn(LocalDate day) {
        return repository.findAll().stream().filter(a -> a.isSellable(day)).toList();
    }

    public Attraction get(AttractionId id) {
        return repository.findById(id).orElseThrow(() -> new AttractionNotFoundException(id));
    }

    // ---------------------------------------------------------------- zmiany

    public Attraction create(Version firstVersion, SalesPeriod salesPeriod) {
        Attraction attraction = new Attraction(firstVersion, salesPeriod);
        repository.save(attraction);
        return attraction;
    }

    public Attraction publish(AttractionId id) {
        Attraction attraction = get(id);
        attraction.publish();
        repository.save(attraction);
        return attraction;
    }

    public Attraction withdraw(AttractionId id) {
        Attraction attraction = get(id);
        attraction.withdraw();
        repository.save(attraction);
        return attraction;
    }

    public Attraction restore(AttractionId id, SalesPeriod newPeriod) {
        Attraction attraction = get(id);
        attraction.restore(newPeriod);
        repository.save(attraction);
        return attraction;
    }

    public Attraction changePrice(AttractionId id, BigDecimal newPrice) {
        Attraction attraction = get(id);
        attraction.changePrice(newPrice);
        repository.save(attraction);
        return attraction;
    }

    // ---------------------------------------------------------------- zakup

    /**
     * Zakup atrakcji. Zwraca migawkę ("paragon"). Samego zamówienia nie zapisujemy,
     * bo to zadanie modułu Ordering (poza zakresem prototypu).
     *
     * @param day dzień zakupu; null = dzisiaj
     */
    public Snapshot buy(AttractionId id, int versionSeen, Map<String, String> chosenFeatures, LocalDate day) {
        return get(id).buy(versionSeen, chosenFeatures, day == null ? today() : day);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }
}
