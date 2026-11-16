package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * [Archetyp: ProductInstance] Egzemplarz sprzedany klientowi, czyli "paragon".
 * Wskazuje typ (attractionId + numer wersji), ale dane ma własne (kopię),
 * więc późniejsze zmiany atrakcji go nie dotyczą.
 */
public record Snapshot(AttractionId attractionId, int version, String name, BigDecimal price,
                       Map<String, String> chosenFeatures, LocalDate boughtOn) {

    public Snapshot {
        chosenFeatures = Map.copyOf(chosenFeatures);
    }
}
