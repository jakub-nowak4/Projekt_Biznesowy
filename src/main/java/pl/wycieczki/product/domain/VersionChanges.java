package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/**
 * Co zmieniamy w nowej wersji. Pole null = bez zmian (dziedziczone z wersji bazowej).
 * Przykład: {@code VersionChanges.price(new BigDecimal("65"))} zmienia tylko cenę.
 */
public record VersionChanges(String name, Duration duration, BigDecimal price,
                             List<FeatureType> features, List<Requirement> requirements) {

    public static VersionChanges price(BigDecimal newPrice) {
        return new VersionChanges(null, null, newPrice, null, null);
    }
}
