package pl.wycieczki.product.domain;

import java.time.LocalDate;

/**
 * Okres SPRZEDAŻY: kiedy można KUPIĆ bilet. Przedział [from, to): dzień "to" już się nie liczy.
 * to == null oznacza sprzedaż bezterminową.
 * <p>
 * Nie mylić z {@link OfferingPeriod} (kiedy atrakcja się ODBYWA) ani z czasem trwania
 * w {@link Version#duration()} (jak długo trwa jedno zwiedzanie). Przykład: park linowy
 * sprzedaje bilety od stycznia, ale działa dopiero od kwietnia.
 */
public record SalesPeriod(LocalDate from, LocalDate to) {

    public SalesPeriod {
        if (from == null) {
            throw new IllegalArgumentException("Początek okresu sprzedaży jest wymagany");
        }
        if (to != null && !to.isAfter(from)) {
            throw new IllegalArgumentException("Koniec okresu sprzedaży musi być po jego początku");
        }
    }

    public boolean contains(LocalDate day) {
        return !day.isBefore(from) && (to == null || day.isBefore(to));
    }

    @Override
    public String toString() {
        return "od " + from + (to == null ? " bezterminowo" : " do " + to);
    }
}
