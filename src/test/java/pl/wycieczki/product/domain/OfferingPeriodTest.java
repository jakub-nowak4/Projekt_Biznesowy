package pl.wycieczki.product.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Czas trwania vs okres oferowania vs okres sprzedaży: trzy różne pojęcia. */
class OfferingPeriodTest {

    static final LocalDate JAN_10 = LocalDate.of(2027, 1, 10);
    static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);    // czwartek
    static final LocalDate APR_5 = LocalDate.of(2027, 4, 5);    // poniedziałek
    static final LocalDate NOV_1 = LocalDate.of(2027, 11, 1);

    /** Park linowy: bilety od stycznia, działa od kwietnia do listopada, wt–nd 10:00–19:00, trwa 2 h. */
    static Attraction ropePark() {
        Set<DayOfWeek> tueToSun = EnumSet.range(DayOfWeek.TUESDAY, DayOfWeek.SUNDAY);
        Attraction a = new Attraction(
                Version.first("Park linowy", Duration.ofHours(2), new BigDecimal("70"), List.of()),
                new SalesPeriod(LocalDate.of(2027, 1, 1), null),
                new OfferingPeriod(APR_1, NOV_1, tueToSun, LocalTime.of(10, 0), LocalTime.of(19, 0)));
        a.publish();
        return a;
    }

    static Snapshot buy(Attraction a, LocalDate purchase, LocalDate visit, LocalTime start) {
        return a.buy(1, Map.of(), VisitorGroup.adults(1), purchase, visit, start);
    }

    @Test
    void ticketCanBeBoughtBeforeTheAttractionIsOffered() {
        Attraction a = ropePark();
        assertTrue(a.isSellable(JAN_10), "sprzedaż już trwa");
        assertFalse(a.isOfferedOn(JAN_10), "ale park jeszcze nie działa");

        Snapshot s = buy(a, JAN_10, APR_1, LocalTime.of(10, 0));
        assertEquals(JAN_10, s.boughtOn());
        assertEquals(APR_1, s.visitDate());
        assertEquals(LocalTime.of(12, 0), s.endTime(), "start + czas trwania");
    }

    @Test
    void visitMustBeOnAnOfferedDay() {
        Attraction a = ropePark();
        BusinessRuleException e = assertThrows(BusinessRuleException.class, () -> buy(a, JAN_10, JAN_10, null));
        assertTrue(e.getMessage().contains("nie odbywa się"), e.getMessage());
        assertThrows(BusinessRuleException.class, () -> buy(a, JAN_10, APR_5, null), "poniedziałek nieczynne");
        assertThrows(BusinessRuleException.class, () -> buy(a, JAN_10, NOV_1, null), "koniec okresu wyłącznie");
    }

    @Test
    void durationMustFitIntoOpeningHours() {
        Attraction a = ropePark();
        assertNotNull(buy(a, JAN_10, APR_1, LocalTime.of(17, 0)), "17:00–19:00 mieści się");
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> buy(a, JAN_10, APR_1, LocalTime.of(17, 30)));
        assertTrue(e.getMessage().contains("17:30–19:30"), e.getMessage());
        assertThrows(BusinessRuleException.class, () -> buy(a, JAN_10, APR_1, LocalTime.of(9, 0)));
    }

    @Test
    void versionLongerThanOpeningHoursIsRejected() {
        Attraction a = ropePark();
        assertThrows(BusinessRuleException.class, () -> a.deriveVersion(1,
                new VersionChanges(null, Duration.ofHours(10), null, null, null), true), "10 h > 9 h otwarcia");
        assertThrows(BusinessRuleException.class,
                () -> a.changeOffering(OfferingPeriod.daily(LocalTime.of(10, 0), LocalTime.of(11, 0))),
                "nowe godziny krótsze niż czas trwania");
    }

    @Test
    void invalidOfferingIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new OfferingPeriod(NOV_1, APR_1, Set.of(), null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new OfferingPeriod(null, null, Set.of(), LocalTime.of(10, 0), null));
        assertThrows(IllegalArgumentException.class,
                () -> OfferingPeriod.daily(LocalTime.of(18, 0), LocalTime.of(10, 0)));
    }

    @Test
    void alwaysOfferedHasNoLimits() {
        OfferingPeriod always = OfferingPeriod.always();
        assertTrue(always.isOfferedOn(JAN_10));
        assertTrue(always.fits(Duration.ofHours(20)));
        assertTrue(always.check(JAN_10, LocalTime.of(3, 0), Duration.ofHours(1)).isEmpty());
    }
}
