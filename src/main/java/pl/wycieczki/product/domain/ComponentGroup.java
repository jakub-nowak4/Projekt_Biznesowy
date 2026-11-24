package pl.wycieczki.product.domain;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;

/**
 * Grupa składników pakietu ("grupa wyboru"): z listy atrakcji klient wybiera od min do max.
 * <pre>
 *   [Wawel]                       min 1, max 1  -> składnik obowiązkowy
 *   [Kopalnia, Jarmark]           min 1, max 1  -> wybierz jedną
 *   [Kolacja w Komnacie Solnej]   min 0, max 1  -> opcjonalnie
 * </pre>
 */
public record ComponentGroup(String name, List<AttractionId> options, int min, int max) {

    public ComponentGroup {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nazwa grupy składników jest wymagana");
        }
        if (options == null || options.isEmpty()) {
            throw new IllegalArgumentException("Grupa '" + name + "' musi mieć co najmniej jedną atrakcję");
        }
        options = List.copyOf(options);
        if (new HashSet<>(options).size() != options.size()) {
            throw new IllegalArgumentException("Grupa '" + name + "' zawiera tę samą atrakcję dwa razy");
        }
        if (min < 0 || max < 1 || min > max || max > options.size()) {
            throw new IllegalArgumentException("Grupa '" + name + "': musi być 0 ≤ min ≤ max ≤ liczba atrakcji ("
                    + options.size() + ") i max ≥ 1, podano min=" + min + ", max=" + max);
        }
    }

    /** Grupa z jedną, obowiązkową atrakcją. */
    public static ComponentGroup mandatory(String name, AttractionId attraction) {
        return new ComponentGroup(name, List.of(attraction), 1, 1);
    }

    /** Wszystkie atrakcje z grupy muszą być wybrane. */
    public boolean isMandatory() {
        return min == options.size();
    }

    public long countSelected(Collection<AttractionId> selected) {
        return options.stream().filter(selected::contains).count();
    }
}
