package pl.wycieczki.product.service;

import org.springframework.stereotype.Service;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.AttractionRelation;
import pl.wycieczki.product.domain.AttractionRelations;
import pl.wycieczki.product.domain.OfferingPeriod;
import pl.wycieczki.product.domain.RelationType;
import pl.wycieczki.product.domain.SalesPeriod;
import pl.wycieczki.product.domain.Snapshot;
import pl.wycieczki.product.domain.Status;
import pl.wycieczki.product.domain.TourPackage;
import pl.wycieczki.product.domain.Trip;
import pl.wycieczki.product.domain.TripItem;
import pl.wycieczki.product.domain.TripSnapshot;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.domain.VersionChanges;
import pl.wycieczki.product.domain.VisitorGroup;
import pl.wycieczki.product.repository.AttractionRepository;
import pl.wycieczki.product.repository.RelationRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * [Archetyp: ProductCatalog] Katalog atrakcji: wejście do modułu Product.
 * Każda operacja: wczytaj -> wywołaj metodę domeny -> zapisz.
 * Reguły biznesowe są w klasach domeny (Attraction, AttractionRelations, Trip), nie tutaj.
 */
@Service
public class CatalogService {

    private final AttractionRepository repository;
    private final RelationRepository relationRepository;
    private final Clock clock;

    public CatalogService(AttractionRepository repository, RelationRepository relationRepository, Clock clock) {
        this.repository = repository;
        this.relationRepository = relationRepository;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- odczyt

    public List<Attraction> findAll() {
        return repository.findAll();
    }

    /** Atrakcje, na które można KUPIĆ bilet danego dnia. */
    public List<Attraction> findSellableOn(LocalDate day) {
        return repository.findAll().stream().filter(a -> a.isSellable(day)).toList();
    }

    /** Aktywne atrakcje, które ODBYWAJĄ SIĘ danego dnia. */
    public List<Attraction> findOfferedOn(LocalDate day) {
        return repository.findAll().stream()
                .filter(a -> a.status() == Status.ACTIVE && a.isOfferedOn(day)).toList();
    }

    public Attraction get(AttractionId id) {
        return repository.findById(id).orElseThrow(() -> new AttractionNotFoundException(id));
    }

    /** Nazwa bieżącej wersji (do komunikatów); dla nieznanego ID zwraca samo ID. */
    public String nameOf(AttractionId id) {
        return repository.findById(id).map(Attraction::name).orElse(id.toString());
    }

    /**
     * Dopasowanie aktywnych atrakcji do grupy: co pasuje, a co nie i dlaczego.
     *
     * @param visitDate opcjonalnie: sprawdź też, czy atrakcja odbywa się tego dnia
     */
    public List<Suitability> suitabilityFor(VisitorGroup group, LocalDate visitDate) {
        return repository.findAll().stream()
                .filter(a -> a.status() == Status.ACTIVE)
                .map(a -> new Suitability(a, a.suitabilityProblems(group, visitDate)))
                .toList();
    }

    // ---------------------------------------------------------------- zmiany atrakcji

    public Attraction create(Version firstVersion, SalesPeriod salesPeriod) {
        return create(firstVersion, salesPeriod, OfferingPeriod.always());
    }

    public Attraction create(Version firstVersion, SalesPeriod salesPeriod, OfferingPeriod offering) {
        Attraction attraction = new Attraction(firstVersion, salesPeriod, offering);
        repository.save(attraction);
        return attraction;
    }

    public Attraction publish(AttractionId id) {
        return change(id, Attraction::publish);
    }

    public Attraction withdraw(AttractionId id) {
        return change(id, Attraction::withdraw);
    }

    public Attraction restore(AttractionId id, SalesPeriod newPeriod) {
        return change(id, a -> a.restore(newPeriod));
    }

    public Attraction changeOffering(AttractionId id, OfferingPeriod offering) {
        return change(id, a -> a.changeOffering(offering));
    }

    // ---------------------------------------------------------------- wersje (drzewo)

    public Attraction changePrice(AttractionId id, BigDecimal newPrice) {
        return change(id, a -> a.changePrice(newPrice));
    }

    /** Nowa wersja jako dziecko dowolnej wersji z drzewa. */
    public Version deriveVersion(AttractionId id, int baseNumber, VersionChanges changes, boolean activate) {
        Attraction attraction = get(id);
        Version created = attraction.deriveVersion(baseNumber, changes, activate);
        repository.save(attraction);
        return created;
    }

    public Attraction activateVersion(AttractionId id, int number) {
        return change(id, a -> a.activateVersion(number));
    }

    // ---------------------------------------------------------------- relacje

    public List<AttractionRelation> relations() {
        return relationRepository.load().all();
    }

    public List<AttractionRelation> relationsOf(AttractionId id) {
        get(id);
        return relationRepository.load().of(id);
    }

    public AttractionRelation addRelation(AttractionId from, AttractionId to, RelationType type) {
        get(from);
        get(to);
        AttractionRelations relations = relationRepository.load();
        AttractionRelation added = relations.add(from, to, type, this::nameOf);
        relationRepository.save(relations);
        return added;
    }

    public void removeRelation(AttractionId from, AttractionId to, RelationType type) {
        AttractionRelations relations = relationRepository.load();
        relations.remove(from, to, type);
        relationRepository.save(relations);
    }

    public AttractionRelations relationGraph() {
        return relationRepository.load();
    }

    // ---------------------------------------------------------------- zakup

    /**
     * Zakup jednej atrakcji = wycieczka z jedną pozycją, więc obowiązują też relacje
     * (np. atrakcji, która czegoś wymaga, nie da się kupić samej).
     *
     * @param purchaseDate dzień zakupu; null = dzisiaj
     * @param visitDate    dzień wizyty; null = dzień zakupu
     */
    public Snapshot buy(AttractionId id, int versionSeen, Map<String, String> features, VisitorGroup group,
                        LocalDate purchaseDate, LocalDate visitDate, LocalTime startTime) {
        ItemOrder order = new ItemOrder(id, versionSeen, features, visitDate, startTime);
        return buyTrip(List.of(order), group, purchaseDate, null).items().getFirst();
    }

    /**
     * Zakup kilku atrakcji razem (wycieczka) albo pakietu. Samego zamówienia nie zapisujemy,
     * bo to zadanie modułu Ordering (poza zakresem prototypu).
     *
     * @param tourPackage pakiet albo null dla wycieczki złożonej samodzielnie
     */
    public TripSnapshot buyTrip(List<ItemOrder> orders, VisitorGroup group, LocalDate purchaseDate,
                                TourPackage tourPackage) {
        if (orders == null || orders.isEmpty()) {
            throw new IllegalArgumentException("Wycieczka musi mieć co najmniej jedną atrakcję");
        }
        LocalDate bought = purchaseDate == null ? today() : purchaseDate;
        List<TripItem> items = orders.stream()
                .map(o -> new TripItem(get(o.attractionId()), o.versionSeen(), o.features(),
                        o.visitDate() == null ? bought : o.visitDate(), o.startTime()))
                .toList();
        return Trip.buy(items, group, bought, relationRepository.load(), this::nameOf, tourPackage);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    private Attraction change(AttractionId id, Consumer<Attraction> operation) {
        Attraction attraction = get(id);
        operation.accept(attraction);
        repository.save(attraction);
        return attraction;
    }
}
