package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * [Archetyp: ProductType] Opis tego, CO sprzedajemy, np. "Wawel z przewodnikiem".
 * Jedna w katalogu. Trzyma wersje, status i okres sprzedaży oraz pilnuje wszystkich reguł.
 *
 * Czysta Java, bez Springa: tu jest cała logika archetypu.
 */
public class Attraction {

    private final AttractionId id;
    private final List<Version> versions = new ArrayList<>();
    private Status status = Status.DRAFT;
    private SalesPeriod salesPeriod;

    public Attraction(Version firstVersion, SalesPeriod salesPeriod) {
        Objects.requireNonNull(firstVersion, "Pierwsza wersja jest wymagana");
        if (firstVersion.number() != 1) {
            throw new IllegalArgumentException("Pierwsza wersja musi mieć numer 1");
        }
        this.id = AttractionId.newId();
        this.versions.add(firstVersion);
        this.salesPeriod = Objects.requireNonNull(salesPeriod, "Okres sprzedaży jest wymagany");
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

    // ---------------------------------------------------------------- wersje

    /** Zmiana ceny tworzy nową wersję. Poprzednie zostają bez zmian. */
    public Version changePrice(BigDecimal newPrice) {
        Version next = current().withPrice(newPrice);
        require(next.price().compareTo(current().price()) != 0, "Nowa cena jest taka sama jak obecna");
        versions.add(next);
        return next;
    }

    // ---------------------------------------------------------------- sprzedaż

    public boolean isSellable(LocalDate day) {
        return status == Status.ACTIVE && salesPeriod.contains(day);
    }

    /**
     * Zakup. Zwraca migawkę ("paragon").
     *
     * @param versionSeen wersja, którą klient widział, np. w koszyku
     * @param chosen      wybrane cechy, np. {"język": "PL"}
     * @param day         dzień zakupu
     */
    public Snapshot buy(int versionSeen, Map<String, String> chosen, LocalDate day) {
        require(isSellable(day), "Nie można kupić: status " + status + ", sprzedaż " + salesPeriod
                + ", dzień zakupu " + day);
        Version seen = version(versionSeen);
        Version current = current();
        require(seen.number() == current.number(), "Oferta się zmieniła: cena " + seen.price()
                + " -> " + current.price() + " (aktualna wersja " + current.number() + ")");
        current.validateChoice(chosen);
        return new Snapshot(id, current.number(), current.name(), current.price(),
                chosen == null ? Map.of() : chosen, day);
    }

    // ---------------------------------------------------------------- odczyt

    public AttractionId id() { return id; }

    public Status status() { return status; }

    public SalesPeriod salesPeriod() { return salesPeriod; }

    public Version current() { return versions.getLast(); }

    public List<Version> versions() { return List.copyOf(versions); }

    public Version version(int number) {
        if (number < 1 || number > versions.size()) {
            throw new IllegalArgumentException("Atrakcja nie ma wersji " + number);
        }
        return versions.get(number - 1);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new BusinessRuleException(message);
        }
    }
}
