package pl.wycieczki.product.service;

import pl.wycieczki.product.domain.AttractionId;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

/**
 * Pozycja zamówienia wycieczki tak, jak przychodzi z zewnątrz: atrakcja tylko przez ID.
 * Serwis wczytuje atrakcję i zamienia to na domenowy {@code TripItem}.
 *
 * @param visitDate null = dzień zakupu
 */
public record ItemOrder(AttractionId attractionId, int versionSeen, Map<String, String> features,
                        LocalDate visitDate, LocalTime startTime) {
}
