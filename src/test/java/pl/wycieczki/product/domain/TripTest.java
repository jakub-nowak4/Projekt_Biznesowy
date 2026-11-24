package pl.wycieczki.product.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** Wycieczki i pakiety: grupy składników, relacje, plan dnia, rabat. */
class TripTest {

    static final LocalDate DAY = LocalDate.of(2027, 5, 7);

    final Attraction wawel = active("Wawel", 2, "120");
    final Attraction mine = active("Kopalnia", 3, "150");
    final Attraction fair = active("Jarmark", 3, "60");
    final Attraction dinner = active("Kolacja", 2, "200");

    final Function<AttractionId, String> nameOf = id -> List.of(wawel, mine, fair, dinner).stream()
            .filter(a -> a.id().equals(id)).findFirst().map(Attraction::name).orElse("?");

    final AttractionRelations relations = new AttractionRelations();

    /** Kraków w jeden dzień: Wawel obowiązkowo, Kopalnia albo Jarmark, opcjonalnie Kolacja; 10% rabatu. */
    final TourPackage krakow = new TourPackage("Kraków w jeden dzień", new BigDecimal("10"), List.of(
            ComponentGroup.mandatory("Zwiedzanie", wawel.id()),
            new ComponentGroup("Popołudnie", List.of(mine.id(), fair.id()), 1, 1),
            new ComponentGroup("Wieczór", List.of(dinner.id()), 0, 1)));

    TripTest() {
        relations.add(dinner.id(), mine.id(), RelationType.REQUIRES, nameOf);
    }

    static Attraction active(String name, int hours, String price) {
        Attraction a = new Attraction(Version.first(name, Duration.ofHours(hours), new BigDecimal(price), List.of()),
                new SalesPeriod(DAY, null));
        a.publish();
        return a;
    }

    static TripItem item(Attraction a, String start) {
        return new TripItem(a, 1, Map.of(), DAY, start == null ? null : LocalTime.parse(start));
    }

    TripSnapshot buy(TourPackage p, VisitorGroup group, TripItem... items) {
        return Trip.buy(List.of(items), group, DAY, relations, nameOf, p);
    }

    @Test
    void packagePriceIsSumOfChosenAttractionsMinusDiscount() {
        TripSnapshot s = buy(krakow, VisitorGroup.adults(2),
                item(wawel, "09:30"), item(mine, "13:00"), item(dinner, "18:00"));
        assertEquals(3, s.items().size());
        assertEquals(new BigDecimal("940.00"), s.subtotal(), "(120 + 150 + 200) × 2 osoby");
        assertEquals(new BigDecimal("846.00"), s.total(), "minus 10%");
        assertEquals("Kraków w jeden dzień", s.packageName());
    }

    @Test
    void packageComponentGroupsAreEnforced() {
        BusinessRuleException missing = assertThrows(BusinessRuleException.class,
                () -> buy(krakow, VisitorGroup.adults(1), item(wawel, null)));
        assertTrue(missing.getMessage().contains("Popołudnie"), missing.getMessage());

        assertThrows(BusinessRuleException.class,
                () -> buy(krakow, VisitorGroup.adults(1), item(wawel, null), item(mine, null), item(fair, null)),
                "w grupie 'Popołudnie' najwyżej 1");
    }

    @Test
    void asymmetricRequirementWorksInsidePackage() {
        // Kopalnia bez kolacji – OK (kopalnia nie wymaga kolacji)
        assertNotNull(buy(krakow, VisitorGroup.adults(1), item(wawel, null), item(mine, null)));
        // Jarmark + kolacja – kolacja wymaga kopalni
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> buy(krakow, VisitorGroup.adults(1), item(wawel, null), item(fair, null), item(dinner, null)));
        assertTrue(e.getMessage().contains("Kolacja wymaga: Kopalnia"), e.getMessage());
    }

    @Test
    void attractionWithRequirementCannotBeBoughtAlone() {
        assertThrows(BusinessRuleException.class, () -> buy(null, VisitorGroup.adults(1), item(dinner, null)));
        TripSnapshot both = buy(null, VisitorGroup.adults(1), item(mine, "14:00"), item(dinner, "18:00"));
        assertEquals(both.subtotal(), both.total(), "bez pakietu nie ma rabatu");
        assertNull(both.packageId());
    }

    @Test
    void attractionsOnTheSameDayCannotOverlap() {
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> buy(krakow, VisitorGroup.adults(1), item(wawel, "10:00"), item(mine, "11:00")));
        assertTrue(e.getMessage().contains("nachodzi"), e.getMessage());
        assertNotNull(buy(krakow, VisitorGroup.adults(1), item(wawel, "10:00"), item(mine, "12:00")),
                "koniec 12:00 = start 12:00 jest OK");
    }

    @Test
    void totalDurationPerDayMustFitGroupCapabilities() {
        VisitorGroup tired = VisitorGroup.adults(2).withMaxDailyTime(Duration.ofHours(4));
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> buy(krakow, tired, item(wawel, null), item(mine, null)));
        assertTrue(e.getMessage().contains("łącznie 5 h"), e.getMessage());
    }

    @Test
    void sameAttractionTwiceOrOutsidePackageIsRejected() {
        assertThrows(BusinessRuleException.class,
                () -> buy(null, VisitorGroup.adults(1), item(wawel, null), item(wawel, null)));
        TourPackage onlyWawel = new TourPackage("Tylko Wawel", BigDecimal.ZERO,
                List.of(ComponentGroup.mandatory("Wawel", wawel.id())));
        assertThrows(BusinessRuleException.class,
                () -> buy(onlyWawel, VisitorGroup.adults(1), item(wawel, null), item(fair, null)));
    }

    @Test
    void packageThatCanNeverBeBoughtIsDetected() {
        TourPackage dinnerWithoutMine = new TourPackage("Sama kolacja", BigDecimal.ZERO,
                List.of(ComponentGroup.mandatory("Kolacja", dinner.id())));
        List<String> problems = dinnerWithoutMine.consistencyProblems(relations, nameOf);
        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("której nie ma w pakiecie"), problems.getFirst());
        assertTrue(krakow.consistencyProblems(relations, nameOf).isEmpty());
    }

    @Test
    void invalidPackagesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ComponentGroup("X", List.of(wawel.id()), 2, 2));
        assertThrows(IllegalArgumentException.class, () -> new TourPackage("X", new BigDecimal("100"),
                List.of(ComponentGroup.mandatory("A", wawel.id()))));
        assertThrows(IllegalArgumentException.class, () -> new TourPackage("X", BigDecimal.ZERO,
                List.of(ComponentGroup.mandatory("A", wawel.id()), ComponentGroup.mandatory("B", wawel.id()))));
        assertThrows(IllegalArgumentException.class, () -> new TourPackage("X", BigDecimal.ZERO,
                List.of(new ComponentGroup("A", List.of(wawel.id()), 0, 1))), "same opcjonalne");
    }
}
