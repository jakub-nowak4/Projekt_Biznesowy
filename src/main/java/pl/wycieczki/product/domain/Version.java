package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Warunki oferty w danej wersji: nazwa, czas trwania, cena, cechy i wymagania wobec grupy.
 * Record jest niezmienny, więc zmiana oferty tworzy NOWĄ wersję, a stara zostaje.
 * <p>
 * Wersje tworzą DRZEWO ({@link VersionTree}): każda wersja poza pierwszą wskazuje rodzica,
 * z którego powstała. Rodzic ma zawsze mniejszy numer, więc w drzewie nie ma cykli.
 *
 * @param number       numer wersji (unikalny w ramach atrakcji, od 1)
 * @param parent       numer wersji, z której powstała; null tylko dla wersji 1 (korzeń)
 * @param duration     CZAS TRWANIA jednego zwiedzania (nie mylić z okresem oferowania i sprzedaży)
 * @param requirements wymagania wobec grupy: wiek, wzrost, niepełnosprawność, liczebność
 */
public record Version(int number, Integer parent, String name, Duration duration, BigDecimal price,
                      List<FeatureType> features, List<Requirement> requirements) {

    public Version {
        if (number < 1) {
            throw new IllegalArgumentException("Numer wersji zaczyna się od 1");
        }
        if (number == 1 && parent != null) {
            throw new IllegalArgumentException("Wersja 1 jest korzeniem drzewa i nie ma rodzica");
        }
        if (number > 1 && (parent == null || parent < 1 || parent >= number)) {
            throw new IllegalArgumentException("Wersja " + number + " musi mieć rodzica o mniejszym numerze");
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
        requirements = List.copyOf(requirements == null ? List.of() : requirements);
        validateRequirements(requirements);
    }

    /** Pierwsza wersja nowej atrakcji (korzeń drzewa wersji). */
    public static Version first(String name, Duration duration, BigDecimal price, List<FeatureType> features) {
        return first(name, duration, price, features, List.of());
    }

    public static Version first(String name, Duration duration, BigDecimal price, List<FeatureType> features,
                                List<Requirement> requirements) {
        return new Version(1, null, name, duration, price, features, requirements);
    }

    /**
     * Nowa wersja-dziecko tej wersji. Pola, których nie zmieniamy (null w changes), są dziedziczone.
     * Ta wersja zostaje bez zmian.
     */
    public Version derive(int newNumber, VersionChanges changes) {
        Objects.requireNonNull(changes, "Zmiany są wymagane");
        return new Version(newNumber, number,
                changes.name() != null ? changes.name() : name,
                changes.duration() != null ? changes.duration() : duration,
                changes.price() != null ? changes.price() : price,
                changes.features() != null ? changes.features() : features,
                changes.requirements() != null ? changes.requirements() : requirements);
    }

    /** Czy obie wersje mają identyczne warunki oferty (pomijając numer i rodzica). */
    public boolean sameTermsAs(Version other) {
        return name.equals(other.name) && duration.equals(other.duration) && price.compareTo(other.price) == 0
                && Set.copyOf(features).equals(Set.copyOf(other.features))
                && Set.copyOf(requirements).equals(Set.copyOf(other.requirements));
    }

    public boolean isRoot() {
        return parent == null;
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

    /**
     * Porównuje wymagania tej wersji z możliwościami grupy.
     *
     * @return lista problemów, pusta gdy grupa może wziąć udział
     */
    public List<String> checkGroup(VisitorGroup group) {
        List<String> problems = new ArrayList<>();
        requirements.stream().map(r -> r.check(group)).flatMap(Optional::stream).forEach(problems::add);
        if (!group.canSpend(duration)) {
            problems.add("Atrakcja trwa " + Texts.duration(duration) + ", a grupa może zwiedzać najwyżej "
                    + Texts.duration(group.maxDailyTime()) + " dziennie");
        }
        return problems;
    }

    private static void validateRequirements(List<Requirement> requirements) {
        Set<Class<?>> kinds = new HashSet<>();
        for (Requirement requirement : requirements) {
            if (!kinds.add(requirement.getClass())) {
                throw new IllegalArgumentException("Wymaganie " + requirement.getClass().getSimpleName()
                        + " występuje dwa razy");
            }
        }
        Integer min = find(requirements, Requirement.MinAge.class).map(Requirement.MinAge::years).orElse(null);
        Integer max = find(requirements, Requirement.MaxAge.class).map(Requirement.MaxAge::years).orElse(null);
        if (min != null && max != null && min > max) {
            throw new IllegalArgumentException("Minimalny wiek (" + min + ") jest większy niż maksymalny (" + max + ")");
        }
    }

    private static <T extends Requirement> Optional<T> find(List<Requirement> requirements, Class<T> kind) {
        return requirements.stream().filter(kind::isInstance).map(kind::cast).findFirst();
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
