package pl.wycieczki.product.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Objects;

/**
 * Jedna pozycja wycieczki: która atrakcja, w jakiej wersji (z koszyka), z jakimi cechami, kiedy.
 *
 * @param startTime godzina rozpoczęcia; null = dowolna w godzinach otwarcia (wtedy nie sprawdzamy nakładania)
 */
public record TripItem(Attraction attraction, int versionSeen, Map<String, String> features,
                       LocalDate visitDate, LocalTime startTime) {

    public TripItem {
        Objects.requireNonNull(attraction, "Atrakcja jest wymagana");
        Objects.requireNonNull(visitDate, "Data wizyty jest wymagana");
        features = features == null ? Map.of() : Map.copyOf(features);
    }
}
