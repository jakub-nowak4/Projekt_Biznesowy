package pl.wycieczki.product.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Testy samej domeny (archetypu), bez Springa: cykl życia, wersje, sprzedaż. */
class AttractionTest {

    static final LocalDate MARCH = LocalDate.of(2027, 3, 1);
    static final LocalDate APRIL = LocalDate.of(2027, 4, 1);
    static final Map<String, String> PL = Map.of("język", "PL");
    static final VisitorGroup TWO_ADULTS = VisitorGroup.adults(2);

    static Attraction wawel(SalesPeriod period) {
        return new Attraction(Version.first("Wawel", Duration.ofHours(2), new BigDecimal("120"),
                List.of(FeatureType.of("język", "PL", "EN"))), period);
    }

    static Attraction activeWawel() {
        Attraction a = wawel(new SalesPeriod(MARCH, null));
        a.publish();
        return a;
    }

    /** Zakup na ten sam dzień, w którym kupujemy. */
    static Snapshot buy(Attraction a, int versionSeen, Map<String, String> features, LocalDate day) {
        return a.buy(versionSeen, features, TWO_ADULTS, day, day, null);
    }

    @Test
    void newAttractionIsDraftAndCannotBeBought() {
        Attraction a = wawel(new SalesPeriod(MARCH, null));
        assertEquals(Status.DRAFT, a.status());
        assertThrows(BusinessRuleException.class, () -> buy(a, 1, PL, MARCH));
    }

    @Test
    void publishedAttractionCanBeBoughtAndReturnsSnapshot() {
        Snapshot s = buy(activeWawel(), 1, PL, MARCH);
        assertEquals(1, s.version());
        assertEquals(new BigDecimal("120.00"), s.unitPrice());
        assertEquals(2, s.participants());
        assertEquals(new BigDecimal("240.00"), s.totalPrice(), "cena jest za osobę");
        assertEquals("PL", s.chosenFeatures().get("język"));
    }

    @Test
    void salesPeriodIsHalfOpen() {
        Attraction a = wawel(new SalesPeriod(MARCH, APRIL));
        a.publish();
        assertFalse(a.isSellable(MARCH.minusDays(1)));
        assertTrue(a.isSellable(MARCH));
        assertTrue(a.isSellable(APRIL.minusDays(1)));
        assertFalse(a.isSellable(APRIL), "dzień końcowy już się nie liczy");
    }

    @Test
    void changingPriceCreatesNewVersionAndKeepsOldOne() {
        Attraction a = activeWawel();
        a.changePrice(new BigDecimal("140"));
        assertEquals(2, a.versions().size());
        assertEquals(new BigDecimal("120.00"), a.version(1).price());
        assertEquals(new BigDecimal("140.00"), a.current().price());
        assertEquals(1, (int) a.current().parent(), "wersja 2 powstała z wersji 1");
    }

    @Test
    void samePriceIsRejected() {
        Attraction a = activeWawel();
        assertThrows(BusinessRuleException.class, () -> a.changePrice(new BigDecimal("120.00")));
    }

    @Test
    void snapshotDoesNotChangeAfterPriceChangeOrWithdrawal() {
        Attraction a = activeWawel();
        Snapshot bought = buy(a, 1, PL, MARCH);
        a.changePrice(new BigDecimal("140"));
        a.withdraw();
        assertEquals(new BigDecimal("120.00"), bought.unitPrice());
        assertEquals(1, bought.version());
    }

    @Test
    void buyingOutdatedVersionIsRejected() {
        Attraction a = activeWawel();
        a.changePrice(new BigDecimal("140"));
        BusinessRuleException e = assertThrows(BusinessRuleException.class, () -> buy(a, 1, PL, MARCH));
        assertTrue(e.getMessage().contains("120.00 -> 140.00"), e.getMessage());
    }

    @Test
    void featureChoiceIsValidated() {
        Attraction a = activeWawel();
        assertThrows(BusinessRuleException.class, () -> buy(a, 1, Map.of("język", "DE"), MARCH));
        assertThrows(BusinessRuleException.class, () -> buy(a, 1, Map.of(), MARCH));
        assertThrows(BusinessRuleException.class, () -> buy(a, 1, Map.of("język", "PL", "parking", "TAK"), MARCH));
    }

    @Test
    void withdrawnAttractionCanBeRestoredWithNewPeriod() {
        Attraction a = activeWawel();
        a.withdraw();
        assertThrows(BusinessRuleException.class, () -> buy(a, 1, PL, MARCH));
        a.restore(new SalesPeriod(APRIL, null));
        assertEquals(Status.ACTIVE, a.status());
        assertFalse(a.isSellable(MARCH));
        assertTrue(a.isSellable(APRIL));
    }

    @Test
    void statusTransitionsAreGuarded() {
        Attraction a = activeWawel();
        assertThrows(BusinessRuleException.class, a::publish);
        assertThrows(BusinessRuleException.class, () -> a.restore(new SalesPeriod(APRIL, null)));
    }

    @Test
    void visitCannotBeBeforePurchase() {
        Attraction a = activeWawel();
        assertThrows(BusinessRuleException.class, () -> a.buy(1, PL, TWO_ADULTS, APRIL, MARCH, null));
    }

    @Test
    void invalidDataIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> Version.first(" ", Duration.ofHours(1), BigDecimal.TEN, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> Version.first("X", Duration.ZERO, BigDecimal.TEN, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> Version.first("X", Duration.ofHours(1), new BigDecimal("-1"), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> Version.first("X", Duration.ofHours(1), new BigDecimal("1.005"), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new SalesPeriod(APRIL, MARCH));
        assertThrows(IllegalArgumentException.class, () -> activeWawel().version(5));
    }
}
