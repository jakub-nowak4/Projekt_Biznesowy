package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

/**
 * [Archetyp: ProductInstance] Egzemplarz sprzedany klientowi, czyli "paragon".
 * Wskazuje typ (attractionId + numer wersji), ale dane ma własne (kopię),
 * więc późniejsze zmiany atrakcji go nie dotyczą.
 *
 * @param unitPrice    cena za osobę z kupionej wersji
 * @param participants liczba uczestników grupy
 * @param totalPrice   unitPrice × participants
 * @param boughtOn     data ZAKUPU (sprawdzana z okresem sprzedaży)
 * @param visitDate    data WIZYTY (sprawdzana z okresem oferowania)
 * @param startTime    godzina rozpoczęcia; null = dowolna w godzinach otwarcia
 * @param duration     czas trwania z kupionej wersji
 */
public record Snapshot(AttractionId attractionId, int version, String name, BigDecimal unitPrice,
                       int participants, BigDecimal totalPrice, Map<String, String> chosenFeatures,
                       LocalDate boughtOn, LocalDate visitDate, LocalTime startTime, Duration duration) {

    public Snapshot {
        chosenFeatures = Map.copyOf(chosenFeatures);
    }

    /** Godzina zakończenia; null, gdy nie podano godziny rozpoczęcia. */
    public LocalTime endTime() {
        return startTime == null ? null : startTime.plus(duration);
    }
}
