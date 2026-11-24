package pl.wycieczki.product.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Okres OFEROWANIA: kiedy atrakcja się ODBYWA, czyli kiedy można na nią przyjść.
 * <p>
 * W modelu są trzy różne pojęcia czasu i każde ma osobną klasę / pole:
 * <pre>
 *   czas trwania   Version.duration   jak długo trwa jedno zwiedzanie        np. 2 h
 *   oferowanie     OfferingPeriod     kiedy atrakcja się odbywa (data wizyty) np. wt–nd 9:30–17:00
 *   sprzedaż       SalesPeriod        kiedy można kupić bilet (data zakupu)  np. od 1 stycznia
 * </pre>
 * Elementy okresu oferowania:
 * <ul>
 *   <li>daty [from, to) – jak w SalesPeriod; null = bez ograniczenia,</li>
 *   <li>dni tygodnia – pusty zbiór = codziennie,</li>
 *   <li>godziny otwarcia [opensAt, closesAt] – oba null = bez ograniczeń godzinowych.</li>
 * </ul>
 * Reguła łącząca: zwiedzanie musi się zmieścić w godzinach otwarcia (start + czas trwania &le; zamknięcie).
 */
public record OfferingPeriod(LocalDate from, LocalDate to, Set<DayOfWeek> days,
                             LocalTime opensAt, LocalTime closesAt) {

    public OfferingPeriod {
        if (from != null && to != null && !to.isAfter(from)) {
            throw new IllegalArgumentException("Koniec okresu oferowania musi być po jego początku");
        }
        days = days == null || days.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(days));
        if ((opensAt == null) != (closesAt == null)) {
            throw new IllegalArgumentException("Podaj obie godziny (otwarcia i zamknięcia) albo żadnej");
        }
        if (opensAt != null && !closesAt.isAfter(opensAt)) {
            throw new IllegalArgumentException("Godzina zamknięcia musi być po godzinie otwarcia");
        }
    }

    /** Atrakcja dostępna codziennie, bez ograniczeń dat i godzin. */
    public static OfferingPeriod always() {
        return new OfferingPeriod(null, null, Set.of(), null, null);
    }

    /** Codziennie w podanych godzinach, bez ograniczeń dat. */
    public static OfferingPeriod daily(LocalTime opensAt, LocalTime closesAt) {
        return new OfferingPeriod(null, null, Set.of(), opensAt, closesAt);
    }

    public boolean hasOpeningHours() {
        return opensAt != null;
    }

    /** Czy atrakcja odbywa się danego dnia (daty + dzień tygodnia). */
    public boolean isOfferedOn(LocalDate day) {
        boolean inDates = (from == null || !day.isBefore(from)) && (to == null || day.isBefore(to));
        boolean onDay = days.isEmpty() || days.contains(day.getDayOfWeek());
        return inDates && onDay;
    }

    /** Czy zwiedzanie o takim czasie trwania w ogóle mieści się w godzinach otwarcia. */
    public boolean fits(Duration duration) {
        return !hasOpeningHours() || duration.compareTo(Duration.between(opensAt, closesAt)) <= 0;
    }

    /**
     * Sprawdza konkretną wizytę: dzień i (jeśli podano) godzinę rozpoczęcia.
     *
     * @return lista naruszeń, pusta gdy wizyta jest możliwa
     */
    public List<String> check(LocalDate visitDate, LocalTime start, Duration duration) {
        List<String> problems = new ArrayList<>();
        if (!isOfferedOn(visitDate)) {
            problems.add("Atrakcja nie odbywa się " + visitDate + " (" + Texts.day(visitDate.getDayOfWeek())
                    + "); oferowana: " + this);
        }
        if (start != null) {
            LocalTime end = start.plus(duration);
            if (end.isBefore(start)) {
                problems.add("Zwiedzanie od " + start + " trwające " + Texts.duration(duration)
                        + " kończyłoby się po północy");
            } else if (hasOpeningHours() && (start.isBefore(opensAt) || end.isAfter(closesAt))) {
                problems.add("Zwiedzanie " + start + "–" + end + " (" + Texts.duration(duration)
                        + ") nie mieści się w godzinach otwarcia " + opensAt + "–" + closesAt);
            }
        }
        return problems;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        if (from == null && to == null) {
            text.append("bez ograniczeń dat");
        } else {
            text.append(from == null ? "" : "od " + from).append(from != null && to != null ? " " : "")
                    .append(to == null ? " bezterminowo" : "do " + to + " (bez tego dnia)");
        }
        text.append(", ").append(days.isEmpty() ? "codziennie" : Texts.days(days));
        if (hasOpeningHours()) {
            text.append(", ").append(opensAt).append("–").append(closesAt);
        }
        return text.toString();
    }
}
