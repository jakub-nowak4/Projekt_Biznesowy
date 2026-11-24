package pl.wycieczki.product.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Wersjonowanie jako drzewo: gałęzie, przełączanie wersji bieżącej, ścieżka do korzenia. */
class VersionTreeTest {

    static final LocalDate DAY = LocalDate.of(2027, 3, 1);

    /**
     * Buduje drzewo:
     * <pre>
     *   v1 50 zł
     *   ├── v2 65 zł
     *   └── v3 40 zł, 45 min (wariant zimowy)
     *       └── v4 45 zł
     * </pre>
     */
    static Attraction cruiseWithBranches() {
        Attraction a = new Attraction(Version.first("Rejs", Duration.ofMinutes(60), new BigDecimal("50"), List.of()),
                new SalesPeriod(DAY, null));
        a.publish();
        a.changePrice(new BigDecimal("65"));                                                    // v2 <- v1
        a.deriveVersion(1, new VersionChanges("Rejs zimowy", Duration.ofMinutes(45),
                new BigDecimal("40"), null, null), false);                                      // v3 <- v1
        a.deriveVersion(3, VersionChanges.price(new BigDecimal("45")), false);                  // v4 <- v3
        return a;
    }

    @Test
    void versionsFormATreeNotAList() {
        Attraction a = cruiseWithBranches();
        VersionTree tree = a.versionTree();

        assertEquals(4, tree.size());
        assertEquals(List.of(2, 3), tree.children(1).stream().map(Version::number).toList(), "v1 ma dwie gałęzie");
        assertEquals(List.of(4), tree.children(3).stream().map(Version::number).toList());
        assertTrue(tree.children(2).isEmpty());
        assertEquals(List.of(1, 3, 4), tree.lineage(4).stream().map(Version::number).toList());
    }

    @Test
    void newBranchInheritsUnchangedFieldsFromItsParent() {
        Attraction a = cruiseWithBranches();
        Version v4 = a.version(4);
        assertEquals("Rejs zimowy", v4.name(), "nazwa z v3, nie z v2");
        assertEquals(Duration.ofMinutes(45), v4.duration());
        assertEquals(new BigDecimal("45.00"), v4.price());
    }

    @Test
    void derivingWithoutActivationKeepsCurrentVersion() {
        Attraction a = cruiseWithBranches();
        assertEquals(2, a.current().number(), "v3 i v4 utworzono bez aktywacji");
    }

    @Test
    void anyVersionFromTheTreeCanBecomeCurrent() {
        Attraction a = cruiseWithBranches();
        a.activateVersion(4);
        assertEquals(4, a.current().number());
        Snapshot s = a.buy(4, Map.of(), VisitorGroup.adults(1), DAY, DAY, null);
        assertEquals(new BigDecimal("45.00"), s.unitPrice());

        a.activateVersion(1); // powrót do korzenia, historia zostaje
        assertEquals(1, a.current().number());
        assertEquals(4, a.versions().size());
    }

    @Test
    void changePriceBranchesFromCurrentVersion() {
        Attraction a = cruiseWithBranches();
        a.activateVersion(3);
        Version v5 = a.changePrice(new BigDecimal("42"));
        assertEquals(5, v5.number());
        assertEquals(3, (int) v5.parent());
        assertEquals("Rejs zimowy", v5.name());
    }

    @Test
    void versionWithoutAnyChangeIsRejected() {
        Attraction a = cruiseWithBranches();
        assertThrows(BusinessRuleException.class,
                () -> a.deriveVersion(2, new VersionChanges(null, null, null, null, null), true));
        assertThrows(BusinessRuleException.class, () -> a.activateVersion(2), "v2 już jest bieżąca");
        assertThrows(IllegalArgumentException.class, () -> a.deriveVersion(9, VersionChanges.price(BigDecimal.ONE), true));
    }

    @Test
    void treeCannotHaveCycles() {
        assertThrows(IllegalArgumentException.class,
                () -> new Version(2, 2, "X", Duration.ofHours(1), BigDecimal.ONE, List.of(), List.of()),
                "rodzic musi mieć mniejszy numer");
        assertThrows(IllegalArgumentException.class,
                () -> new Version(1, null, "X", Duration.ofHours(1), BigDecimal.ONE, List.of(), List.of())
                        .derive(1, VersionChanges.price(BigDecimal.TEN)));
    }
}
