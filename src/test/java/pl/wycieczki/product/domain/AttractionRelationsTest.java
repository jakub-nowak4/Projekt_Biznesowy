package pl.wycieczki.product.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static pl.wycieczki.product.domain.RelationType.*;

/** Relacje między atrakcjami; szczególnie asymetryczna zależność "wymaga". */
class AttractionRelationsTest {

    final AttractionId mine = AttractionId.newId();
    final AttractionId dinner = AttractionId.newId();
    final AttractionId fair = AttractionId.newId();
    final AttractionId wawel = AttractionId.newId();
    final AttractionId boat = AttractionId.newId();

    final Map<AttractionId, String> names = Map.of(mine, "Kopalnia", dinner, "Kolacja", fair, "Jarmark",
            wawel, "Wawel", boat, "Rejs");
    final Function<AttractionId, String> nameOf = names::get;

    @Test
    void requiresIsAsymmetric() {
        AttractionRelations r = new AttractionRelations();
        r.add(dinner, mine, REQUIRES, nameOf);

        assertEquals(Set.of(mine), r.directlyRequiredBy(dinner), "kolacja wymaga kopalni");
        assertTrue(r.directlyRequiredBy(mine).isEmpty(), "ale kopalnia NIE wymaga kolacji");

        assertTrue(r.checkSelection(List.of(mine), nameOf).isEmpty(), "sama kopalnia – OK");
        List<String> dinnerAlone = r.checkSelection(List.of(dinner), nameOf);
        assertEquals(1, dinnerAlone.size(), "sama kolacja – brakuje kopalni");
        assertTrue(dinnerAlone.getFirst().startsWith("Kolacja wymaga: Kopalnia"), dinnerAlone.getFirst());
        assertTrue(r.checkSelection(List.of(dinner, mine), nameOf).isEmpty(), "razem – OK");
    }

    @Test
    void reverseOfAsymmetricRelationIsADifferentRelation() {
        AttractionRelations r = new AttractionRelations();
        r.add(dinner, mine, REQUIRES, nameOf);
        r.add(mine, dinner, REQUIRES, nameOf); // wzajemne wymaganie trzeba dodać jawnie
        assertEquals(2, r.all().size());
        assertThrows(BusinessRuleException.class, () -> r.add(dinner, mine, REQUIRES, nameOf), "duplikat");
    }

    @Test
    void symmetricRelationWorksBothWaysAndIsStoredOnce() {
        AttractionRelations r = new AttractionRelations();
        r.add(fair, boat, EXCLUDES, nameOf);
        assertTrue(r.excludes(fair, boat));
        assertTrue(r.excludes(boat, fair));
        assertThrows(BusinessRuleException.class, () -> r.add(boat, fair, EXCLUDES, nameOf),
                "B wyklucza A to ta sama relacja co A wyklucza B");
        assertEquals(1, r.checkSelection(List.of(boat, fair), nameOf).size());
    }

    @Test
    void requirementIsTransitive() {
        AttractionRelations r = new AttractionRelations();
        r.add(dinner, mine, REQUIRES, nameOf);
        r.add(mine, wawel, REQUIRES, nameOf);
        assertEquals(Set.of(mine, wawel), r.allRequiredBy(dinner));
        assertEquals(1, r.checkSelection(List.of(dinner, mine), nameOf).size(), "kopalnia potrzebuje Wawelu");
    }

    @Test
    void contradictoryRelationsAreRejected() {
        AttractionRelations r = new AttractionRelations();
        r.add(dinner, mine, REQUIRES, nameOf);
        assertThrows(BusinessRuleException.class, () -> r.add(mine, dinner, EXCLUDES, nameOf),
                "kolacja wymaga kopalni, więc nie mogą się wykluczać");

        r.add(mine, wawel, REQUIRES, nameOf);
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> r.add(dinner, wawel, EXCLUDES, nameOf), "pośrednio: kolacja -> kopalnia -> Wawel");
        assertTrue(e.getMessage().contains("Sprzeczne"), e.getMessage());
        assertEquals(2, r.all().size(), "odrzucona relacja nie została dodana");
    }

    @Test
    void complementsOnlyRecommends() {
        AttractionRelations r = new AttractionRelations();
        r.add(wawel, fair, COMPLEMENTS, nameOf);
        assertTrue(r.checkSelection(List.of(wawel), nameOf).isEmpty(), "nic nie blokuje");
        assertEquals(Set.of(fair), r.recommendationsFor(List.of(wawel)));
        assertEquals(Set.of(wawel), r.recommendationsFor(List.of(fair)), "symetryczna");
    }

    @Test
    void relationCanBeRemovedAndSelfRelationIsInvalid() {
        AttractionRelations r = new AttractionRelations();
        r.add(dinner, mine, REQUIRES, nameOf);
        r.remove(dinner, mine, REQUIRES);
        assertTrue(r.all().isEmpty());
        assertThrows(BusinessRuleException.class, () -> r.remove(dinner, mine, REQUIRES));
        assertThrows(IllegalArgumentException.class, () -> r.add(mine, mine, EXCLUDES, nameOf));
    }
}
