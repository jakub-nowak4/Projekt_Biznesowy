package pl.wycieczki.product.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Wszystkie relacje między atrakcjami w katalogu (graf skierowany).
 * <ul>
 *   <li>WYMAGA (asymetryczna) – krawędź skierowana A → B; działa przechodnio:
 *       jeśli A wymaga B, a B wymaga C, to kupując A trzeba mieć też C,</li>
 *   <li>WYKLUCZA (symetryczna) – A i B nie mogą być w jednej wycieczce,</li>
 *   <li>UZUPEŁNIA (symetryczna) – tylko rekomendacja.</li>
 * </ul>
 * Graf pilnuje spójności: nie przyjmie relacji, po której jakaś atrakcja wymagałaby
 * (choćby pośrednio) dwóch atrakcji wykluczających się nawzajem – takiej atrakcji
 * nie dałoby się nigdy kupić.
 */
public final class AttractionRelations {

    private final Set<AttractionRelation> relations = new LinkedHashSet<>();

    /**
     * Dodaje relację.
     *
     * @param nameOf nazwy atrakcji do komunikatów
     * @throws BusinessRuleException gdy relacja już istnieje albo prowadzi do sprzeczności
     */
    public AttractionRelation add(AttractionId from, AttractionId to, RelationType type,
                                  Function<AttractionId, String> nameOf) {
        AttractionRelation relation = new AttractionRelation(from, to, type).normalized();
        if (relations.contains(relation)) {
            throw new BusinessRuleException("Relacja już istnieje: " + describe(relation, nameOf));
        }
        AttractionRelations tentative = new AttractionRelations();
        tentative.relations.addAll(relations);
        tentative.relations.add(relation);
        BusinessRuleException.throwIfAny(tentative.contradictions(nameOf));
        relations.add(relation);
        return relation;
    }

    public void remove(AttractionId from, AttractionId to, RelationType type) {
        AttractionRelation relation = new AttractionRelation(from, to, type).normalized();
        if (!relations.remove(relation)) {
            throw new BusinessRuleException("Nie ma takiej relacji");
        }
    }

    // ---------------------------------------------------------------- odczyt

    public List<AttractionRelation> all() {
        return List.copyOf(relations);
    }

    /** Relacje, w których bierze udział atrakcja (jako źródło albo cel). */
    public List<AttractionRelation> of(AttractionId id) {
        return relations.stream().filter(r -> r.involves(id)).toList();
    }

    /** Atrakcje, których dana atrakcja wymaga BEZPOŚREDNIO. */
    public Set<AttractionId> directlyRequiredBy(AttractionId id) {
        Set<AttractionId> result = new LinkedHashSet<>();
        for (AttractionRelation r : relations) {
            if (r.type() == RelationType.REQUIRES && r.from().equals(id)) {
                result.add(r.to());
            }
        }
        return result;
    }

    /** Atrakcje, których dana atrakcja wymaga bezpośrednio lub pośrednio (domknięcie przechodnie). */
    public Set<AttractionId> allRequiredBy(AttractionId id) {
        Set<AttractionId> result = new LinkedHashSet<>();
        Deque<AttractionId> toVisit = new ArrayDeque<>(directlyRequiredBy(id));
        while (!toVisit.isEmpty()) {
            AttractionId next = toVisit.poll();
            if (!next.equals(id) && result.add(next)) {
                toVisit.addAll(directlyRequiredBy(next));
            }
        }
        return result;
    }

    public boolean excludes(AttractionId a, AttractionId b) {
        return relations.stream().anyMatch(r -> r.type() == RelationType.EXCLUDES && r.connects(a, b));
    }

    // ---------------------------------------------------------------- reguły

    /**
     * Sprawdza zestaw atrakcji kupowanych razem (wycieczkę lub pakiet).
     *
     * @return lista naruszeń, pusta gdy zestaw jest poprawny
     */
    public List<String> checkSelection(Collection<AttractionId> selected, Function<AttractionId, String> nameOf) {
        Set<String> problems = new LinkedHashSet<>();
        for (AttractionId a : selected) {
            for (AttractionId required : directlyRequiredBy(a)) {
                if (!selected.contains(required)) {
                    problems.add(nameOf.apply(a) + " wymaga: " + nameOf.apply(required)
                            + " – dodaj ją do tej samej wycieczki");
                }
            }
        }
        for (AttractionRelation r : relations) {
            if (r.type() == RelationType.EXCLUDES && selected.contains(r.from()) && selected.contains(r.to())) {
                problems.add(describe(r, nameOf) + " – nie można ich kupić razem");
            }
        }
        return new ArrayList<>(problems);
    }

    /** Atrakcje polecane do zestawu (UZUPEŁNIA), których jeszcze w nim nie ma. */
    public Set<AttractionId> recommendationsFor(Collection<AttractionId> selected) {
        Set<AttractionId> result = new LinkedHashSet<>();
        for (AttractionRelation r : relations) {
            if (r.type() != RelationType.COMPLEMENTS) {
                continue;
            }
            if (selected.contains(r.from()) && !selected.contains(r.to())) {
                result.add(r.to());
            }
            if (selected.contains(r.to()) && !selected.contains(r.from())) {
                result.add(r.from());
            }
        }
        return result;
    }

    /** Sprzeczności: atrakcja, której kupno wymusza kupno dwóch wykluczających się atrakcji. */
    private List<String> contradictions(Function<AttractionId, String> nameOf) {
        Set<String> problems = new LinkedHashSet<>();
        for (AttractionRelation r : relations) {
            if (r.type() != RelationType.REQUIRES) {
                continue;
            }
            AttractionId buyer = r.from();
            Set<AttractionId> mustHave = new LinkedHashSet<>();
            mustHave.add(buyer);
            mustHave.addAll(allRequiredBy(buyer));
            for (AttractionRelation ex : relations) {
                if (ex.type() == RelationType.EXCLUDES && mustHave.contains(ex.from()) && mustHave.contains(ex.to())) {
                    problems.add("Sprzeczne relacje: " + nameOf.apply(buyer) + " wymaga (także pośrednio) "
                            + names(allRequiredBy(buyer), nameOf) + ", a " + describe(ex, nameOf));
                }
            }
        }
        return new ArrayList<>(problems);
    }

    public static String describe(AttractionRelation r, Function<AttractionId, String> nameOf) {
        return nameOf.apply(r.from()) + " " + r.type().label() + " " + nameOf.apply(r.to());
    }

    private static String names(Collection<AttractionId> ids, Function<AttractionId, String> nameOf) {
        return String.join(", ", ids.stream().map(nameOf).toList());
    }
}
