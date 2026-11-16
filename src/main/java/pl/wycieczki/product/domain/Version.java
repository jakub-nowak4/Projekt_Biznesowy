package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Warunki oferty w danej wersji: nazwa, czas trwania, cena, cechy.
 * Record jest niezmienny, więc zmiana oferty tworzy NOWĄ wersję, a stara zostaje.
 */
public record Version(int number, String name, Duration duration, BigDecimal price, List<FeatureType> features) {

    public Version {
        if (number < 1) {
            throw new IllegalArgumentException("Numer wersji zaczyna się od 1");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nazwa atrakcji jest wymagana");
        }
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("Czas trwania musi być dodatni");
        }
        price = normalizePrice(price);
        features = List.copyOf(features == null ? List.of() : features);
        Set<String> names = new HashSet<>();
        for (FeatureType feature : features) {
            if (!names.add(feature.name())) {
                throw new IllegalArgumentException("Cecha '" + feature.name() + "' występuje dwa razy");
            }
        }
    }

    /** Pierwsza wersja nowej atrakcji. */
    public static Version first(String name, Duration duration, BigDecimal price, List<FeatureType> features) {
        return new Version(1, name, duration, price, features);
    }

    /** Następna wersja z nową ceną. Ta wersja zostaje bez zmian. */
    public Version withPrice(BigDecimal newPrice) {
        return new Version(number + 1, name, duration, newPrice, features);
    }

    /** Każda cecha musi być wybrana i mieć dozwoloną wartość. Nieznanych cech nie przyjmujemy. */
    public void validateChoice(Map<String, String> chosen) {
        Map<String, String> choice = chosen == null ? Map.of() : chosen;
        for (FeatureType feature : features) {
            String value = choice.get(feature.name());
            if (value == null) {
                throw new BusinessRuleException("Nie wybrano cechy '" + feature.name() + "'");
            }
            if (!feature.allows(value)) {
                throw new BusinessRuleException("Cecha '" + feature.name() + "' musi być jedną z "
                        + new TreeSet<>(feature.allowedValues()) + ", podano: " + value);
            }
        }
        for (String key : choice.keySet()) {
            if (features.stream().noneMatch(f -> f.name().equals(key))) {
                throw new BusinessRuleException("Atrakcja nie ma cechy '" + key + "'");
            }
        }
    }

    private static BigDecimal normalizePrice(BigDecimal price) {
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Cena jest wymagana i nie może być ujemna");
        }
        try {
            return price.setScale(2, RoundingMode.UNNECESSARY); // 120 -> 120.00
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Cena może mieć najwyżej 2 miejsca po przecinku");
        }
    }
}
