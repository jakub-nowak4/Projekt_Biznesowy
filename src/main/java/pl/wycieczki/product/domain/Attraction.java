package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * [Archetyp: ProductType] Opis tego, CO sprzedajemy, np. "Wawel z przewodnikiem".
 * Jedna w katalogu. Trzyma drzewo wersji, status, okres sprzedaży i okres oferowania
 * oraz pilnuje wszystkich reguł dotyczących pojedynczej atrakcji.
 * Reguły MIĘDZY atrakcjami (relacje, pakiety, plan dnia) są w {@link Trip}.
 *
 * Czysta Java, bez Springa: tu jest cała logika archetypu.
 */
public class Attraction {

    private final AttractionId id;
    private final VersionTree versions;
    private Status status = Status.DRAFT;
    private SalesPeriod salesPeriod;
    private OfferingPeriod offering;

    public Attraction(Version firstVersion, SalesPeriod salesPeriod) {
        this(firstVersion, salesPeriod, OfferingPeriod.always());
    }

    public Attraction(Version firstVersion, SalesPeriod salesPeriod, OfferingPeriod offering) {
        this.id = AttractionId.newId();
        this.versions = new VersionTree(firstVersion);
        this.salesPeriod = Objects.requireNonNull(salesPeriod, "Okres sprzedaży jest wymagany");
        this.offering = Objects.requireNonNull(offering, "Okres oferowania jest wymagany");
        requireFits(offering, firstVersion);
    }

    // ---------------------------------------------------------------- cykl życia

    public void publish() {
        require(status == Status.DRAFT, "Opublikować można tylko szkic (status: " + status + ")");
        status = Status.ACTIVE;
    }

    public void withdraw() {
        require(status == Status.ACTIVE, "Wycofać można tylko aktywną atrakcję (status: " + status + ")");
        status = Status.WITHDRAWN; // NIE usuwamy: ktoś mógł ją już kupić
    }

    public void restore(SalesPeriod newPeriod) {
        require(status == Status.WITHDRAWN, "Przywrócić można tylko wycofaną atrakcję (status: " + status + ")");
        salesPeriod = Objects.requireNonNull(newPeriod, "Nowy okres sprzedaży jest wymagany");
        status = Status.ACTIVE;
    }

    // ---------------------------------------------------------------- wersje (drzewo)

    /** Zmiana ceny = nowa wersja-dziecko bieżącej wersji, od razu bieżąca. Poprzednie zostają bez zmian. */
    public Version changePrice(BigDecimal newPrice) {
        Version current = current();
        Version probe = current.derive(current.number() + 1, VersionChanges.price(newPrice)); // tylko walidacja ceny
        require(probe.price().compareTo(current.price()) != 0, "Nowa cena jest taka sama jak obecna");
        return deriveVersion(current.number(), VersionChanges.price(newPrice), true);
    }

    /**
     * Nowa gałąź w drzewie wersji: wersja-dziecko DOWOLNEJ wersji (nie tylko bieżącej).
     *
     * @param baseNumber wersja, z której wychodzimy
     * @param changes    co się zmienia (null w polu = dziedziczone)
     * @param activate   czy od razu sprzedawać nową wersję
     */
    public Version deriveVersion(int baseNumber, VersionChanges changes, boolean activate) {
        Version base = versions.get(baseNumber);
        requireFits(offering, base.derive(base.number() + 1, changes)); // sprawdź przed dodaniem do drzewa
        Version next = versions.derive(baseNumber, changes);
        if (activate) {
            versions.activate(next.number());
        }
        return next;
    }

    /** Przełącza sprzedaż na inną wersję z drzewa, np. powrót do starszej gałęzi. */
    public void activateVersion(int number) {
        requireFits(offering, versions.get(number));
        versions.activate(number);
    }

    // ---------------------------------------------------------------- oferowanie

    /** Zmiana okresu oferowania (dat, dni, godzin). Bieżąca wersja musi się zmieścić w godzinach. */
    public void changeOffering(OfferingPeriod newOffering) {
        Objects.requireNonNull(newOffering, "Okres oferowania jest wymagany");
        requireFits(newOffering, current());
        offering = newOffering;
    }

    public boolean isOfferedOn(LocalDate day) {
        return offering.isOfferedOn(day);
    }

    // ---------------------------------------------------------------- sprzedaż

    /** Czy można KUPIĆ bilet danego dnia (status + okres sprzedaży). */
    public boolean isSellable(LocalDate day) {
        return status == Status.ACTIVE && salesPeriod.contains(day);
    }

    /**
     * Czy atrakcja pasuje do grupy (wymagania bieżącej wersji vs możliwości grupy)
     * i, jeśli podano datę, czy odbywa się tego dnia.
     *
     * @return lista problemów, pusta = pasuje
     */
    public List<String> suitabilityProblems(VisitorGroup group, LocalDate visitDate) {
        List<String> problems = new ArrayList<>();
        if (visitDate != null) {
            problems.addAll(offering.check(visitDate, null, current().duration()));
        }
        problems.addAll(current().checkGroup(group));
        return problems;
    }

    /**
     * Zakup dla grupy. Zwraca migawkę ("paragon").
     *
     * @param versionSeen  wersja, którą klient widział, np. w koszyku
     * @param chosen       wybrane cechy, np. {"język": "PL"}
     * @param group        grupa zwiedzająca (cena jest za osobę)
     * @param purchaseDate dzień ZAKUPU – sprawdzany z okresem sprzedaży
     * @param visitDate    dzień WIZYTY – sprawdzany z okresem oferowania
     * @param startTime    godzina rozpoczęcia (opcjonalna) – zwiedzanie musi się zmieścić w godzinach otwarcia
     */
    public Snapshot buy(int versionSeen, Map<String, String> chosen, VisitorGroup group,
                        LocalDate purchaseDate, LocalDate visitDate, LocalTime startTime) {
        Objects.requireNonNull(group, "Grupa zwiedzająca jest wymagana");
        Objects.requireNonNull(purchaseDate, "Data zakupu jest wymagana");
        Objects.requireNonNull(visitDate, "Data wizyty jest wymagana");
        require(isSellable(purchaseDate), "Nie można kupić: status " + status + ", sprzedaż " + salesPeriod
                + ", dzień zakupu " + purchaseDate);
        require(!visitDate.isBefore(purchaseDate), "Data wizyty " + visitDate + " jest przed datą zakupu " + purchaseDate);

        Version seen = versions.get(versionSeen);
        Version current = current();
        require(seen.number() == current.number(), "Oferta się zmieniła: cena " + seen.price()
                + " -> " + current.price() + " (aktualna wersja " + current.number() + ")");
        current.validateChoice(chosen);

        List<String> problems = new ArrayList<>(offering.check(visitDate, startTime, current.duration()));
        problems.addAll(current.checkGroup(group));
        BusinessRuleException.throwIfAny(problems);

        BigDecimal total = current.price().multiply(BigDecimal.valueOf(group.size()));
        return new Snapshot(id, current.number(), current.name(), current.price(), group.size(), total,
                chosen == null ? Map.of() : chosen, purchaseDate, visitDate, startTime, current.duration());
    }

    // ---------------------------------------------------------------- odczyt

    public AttractionId id() { return id; }

    public Status status() { return status; }

    public SalesPeriod salesPeriod() { return salesPeriod; }

    public OfferingPeriod offering() { return offering; }

    public Version current() { return versions.current(); }

    /** Wszystkie wersje w kolejności numerów (płasko). Strukturę drzewa daje {@link #versionTree()}. */
    public List<Version> versions() { return versions.all(); }

    public VersionTree versionTree() { return versions; }

    public Version version(int number) { return versions.get(number); }

    public String name() { return current().name(); }

    // ---------------------------------------------------------------- pomocnicze

    private static void requireFits(OfferingPeriod offering, Version version) {
        if (!offering.fits(version.duration())) {
            throw new BusinessRuleException("Czas trwania " + Texts.duration(version.duration())
                    + " nie mieści się w godzinach otwarcia " + offering.opensAt() + "–" + offering.closesAt());
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new BusinessRuleException(message);
        }
    }
}
