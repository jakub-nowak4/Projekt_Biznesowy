package pl.wycieczki.product.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * [Archetyp: PackageType] Pakiet wycieczek: gotowy zestaw atrakcji sprzedawany razem, z rabatem.
 * <p>
 * Pakiet składa się z grup składników ({@link ComponentGroup}), np. "Kraków w jeden dzień":
 * <pre>
 *   Zwiedzanie   Wawel                       obowiązkowo
 *   Popołudnie   Kopalnia | Jarmark          wybierz jedną
 *   Wieczór      Kolacja w Komnacie Solnej   opcjonalnie
 * </pre>
 * Pakiet NIE kopiuje atrakcji – zna je tylko przez ID. Cena pakietu to suma cen wybranych
 * atrakcji (bieżących wersji) pomniejszona o rabat pakietu.
 * Przy zakupie obowiązują też relacje między atrakcjami (np. kolacja wymaga kopalni),
 * więc wybór "Jarmark + Kolacja" zostanie odrzucony.
 */
public class TourPackage {

    private final PackageId id;
    private final String name;
    private final BigDecimal discountPercent;
    private final List<ComponentGroup> groups;

    public TourPackage(String name, BigDecimal discountPercent, List<ComponentGroup> groups) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nazwa pakietu jest wymagana");
        }
        if (groups == null || groups.isEmpty()) {
            throw new IllegalArgumentException("Pakiet musi mieć co najmniej jedną grupę składników");
        }
        this.id = PackageId.newId();
        this.name = name;
        this.discountPercent = normalizeDiscount(discountPercent);
        this.groups = List.copyOf(groups);

        Set<String> groupNames = new HashSet<>();
        Set<AttractionId> seen = new HashSet<>();
        for (ComponentGroup group : this.groups) {
            if (!groupNames.add(group.name())) {
                throw new IllegalArgumentException("Grupa '" + group.name() + "' występuje w pakiecie dwa razy");
            }
            for (AttractionId option : group.options()) {
                if (!seen.add(option)) {
                    throw new IllegalArgumentException("Atrakcja " + option + " jest w więcej niż jednej grupie pakietu");
                }
            }
        }
        if (this.groups.stream().allMatch(g -> g.min() == 0)) {
            throw new IllegalArgumentException("Pakiet nie może składać się wyłącznie z opcjonalnych grup");
        }
    }

    /**
     * Sprawdza, czy pakiet da się w ogóle kupić przy obecnych relacjach:
     * <ul>
     *   <li>każda atrakcja z pakietu, która czegoś wymaga, musi mieć to wymaganie w pakiecie,</li>
     *   <li>obowiązkowe składniki nie mogą się wzajemnie wykluczać.</li>
     * </ul>
     */
    public List<String> consistencyProblems(AttractionRelations relations, Function<AttractionId, String> nameOf) {
        Set<String> problems = new LinkedHashSet<>();
        Set<AttractionId> all = attractionIds();
        for (AttractionId option : all) {
            for (AttractionId required : relations.allRequiredBy(option)) {
                if (!all.contains(required)) {
                    problems.add(nameOf.apply(option) + " wymaga: " + nameOf.apply(required)
                            + ", której nie ma w pakiecie – tej opcji nie dałoby się kupić");
                }
            }
        }
        List<AttractionId> mandatory = groups.stream().filter(ComponentGroup::isMandatory)
                .flatMap(g -> g.options().stream()).toList();
        for (AttractionId a : mandatory) {
            for (AttractionId b : mandatory) {
                if (a.value().compareTo(b.value()) < 0 && relations.excludes(a, b)) {
                    problems.add("Obowiązkowe składniki się wykluczają: " + nameOf.apply(a) + " i " + nameOf.apply(b));
                }
            }
        }
        return new ArrayList<>(problems);
    }

    /**
     * Sprawdza wybór klienta względem grup składników.
     *
     * @return lista naruszeń, pusta gdy wybór pasuje do pakietu
     */
    public List<String> checkSelection(Collection<AttractionId> selected, Function<AttractionId, String> nameOf) {
        List<String> problems = new ArrayList<>();
        Set<AttractionId> all = attractionIds();
        for (AttractionId id : selected) {
            if (!all.contains(id)) {
                problems.add(nameOf.apply(id) + " nie należy do pakietu '" + name + "'");
            }
        }
        for (ComponentGroup group : groups) {
            long count = group.countSelected(selected);
            String options = String.join(", ", group.options().stream().map(nameOf).toList());
            if (count < group.min()) {
                problems.add("Grupa '" + group.name() + "': wybierz co najmniej " + group.min() + " z: " + options);
            } else if (count > group.max()) {
                problems.add("Grupa '" + group.name() + "': można wybrać najwyżej " + group.max() + " z: " + options);
            }
        }
        return problems;
    }

    /** Wszystkie atrakcje, które mogą wejść do pakietu. */
    public Set<AttractionId> attractionIds() {
        Set<AttractionId> ids = new LinkedHashSet<>();
        groups.forEach(g -> ids.addAll(g.options()));
        return ids;
    }

    public PackageId id() { return id; }

    public String name() { return name; }

    public BigDecimal discountPercent() { return discountPercent; }

    public List<ComponentGroup> groups() { return groups; }

    private static BigDecimal normalizeDiscount(BigDecimal discount) {
        BigDecimal value = discount == null ? BigDecimal.ZERO : discount;
        if (value.signum() < 0 || value.compareTo(new BigDecimal("100")) >= 0) {
            throw new IllegalArgumentException("Rabat pakietu musi być z zakresu 0–99,99%");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Rabat może mieć najwyżej 2 miejsca po przecinku");
        }
    }
}
