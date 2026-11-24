package pl.wycieczki.product.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static pl.wycieczki.product.domain.Requirement.*;

/** Możliwości grupy zwiedzającej vs wymagania atrakcji (wiek, wzrost, niepełnosprawność, liczebność). */
class VisitorGroupTest {

    static final LocalDate DAY = LocalDate.of(2027, 5, 5);

    static Attraction withRequirements(Duration duration, Requirement... requirements) {
        Attraction a = new Attraction(Version.first("Park linowy", duration, new BigDecimal("70"),
                List.of(), List.of(requirements)), new SalesPeriod(DAY, null));
        a.publish();
        return a;
    }

    static List<String> problems(Attraction a, VisitorGroup group) {
        return a.suitabilityProblems(group, null);
    }

    @Test
    void ageRequirements() {
        Attraction a = withRequirements(Duration.ofHours(2), new MinAge(8), new MaxAge(60));
        assertTrue(problems(a, VisitorGroup.of(Participant.of(8, 130), Participant.of(60, 170))).isEmpty());
        List<String> tooYoung = problems(a, VisitorGroup.of(Participant.of(40, 180), Participant.of(6, 115)));
        assertEquals(1, tooYoung.size());
        assertTrue(tooYoung.getFirst().contains("najmłodszy ma 6"), tooYoung.getFirst());
        assertEquals(1, problems(a, VisitorGroup.of(Participant.of(61, 170))).size());
    }

    @Test
    void heightRequirementTreatsMissingHeightAsNotMet() {
        Attraction a = withRequirements(Duration.ofHours(2), new MinHeight(130));
        assertTrue(problems(a, VisitorGroup.of(Participant.of(10, 130))).isEmpty());
        List<String> p = problems(a, VisitorGroup.of(Participant.of(9, 125), Participant.of(35, null)));
        assertEquals(1, p.size());
        assertTrue(p.getFirst().contains("za niskich: 1") && p.getFirst().contains("bez podanego wzrostu: 1"),
                p.getFirst());
    }

    @Test
    void disabilityRequirement() {
        Attraction a = withRequirements(Duration.ofHours(3), NotAdaptedFor.of(Need.WHEELCHAIR, Need.LIMITED_MOBILITY));
        assertTrue(problems(a, VisitorGroup.of(Participant.of(30, 170, Need.DEAF))).isEmpty(),
                "niesłyszący może wziąć udział");
        List<String> p = problems(a, VisitorGroup.of(Participant.of(30, 170), Participant.of(70, 160, Need.WHEELCHAIR)));
        assertEquals(1, p.size());
        assertTrue(p.getFirst().contains("osób na wózku"), p.getFirst());
    }

    @Test
    void groupLevelRequirements() {
        Attraction a = withRequirements(Duration.ofHours(2), new GroupSize(2, 3), new AdultSupervision(14));
        assertTrue(problems(a, VisitorGroup.of(Participant.of(40, 180), Participant.of(10, 140))).isEmpty());
        assertEquals(1, problems(a, VisitorGroup.of(Participant.of(15, 160), Participant.of(10, 140))).size(),
                "dzieci bez dorosłego");
        assertEquals(1, problems(a, VisitorGroup.adults(4)).size(), "za duża grupa");
        assertEquals(1, problems(a, VisitorGroup.adults(1)).size(), "za mała grupa");
    }

    @Test
    void groupDailyTimeLimitIsAGroupCapability() {
        Attraction threeHours = withRequirements(Duration.ofHours(3));
        VisitorGroup family = VisitorGroup.of(Participant.of(35, 175), Participant.of(5, 110))
                .withMaxDailyTime(Duration.ofHours(2));
        List<String> p = problems(threeHours, family);
        assertEquals(1, p.size());
        assertTrue(p.getFirst().contains("najwyżej 2 h"), p.getFirst());
    }

    @Test
    void allProblemsAreReportedAtOnceWhenBuying() {
        Attraction a = withRequirements(Duration.ofHours(2), new MinAge(8), new MinHeight(130),
                NotAdaptedFor.of(Need.WHEELCHAIR));
        VisitorGroup group = VisitorGroup.of(Participant.of(6, 110), Participant.of(40, 175, Need.WHEELCHAIR));
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> a.buy(1, Map.of(), group, DAY, DAY, null));
        assertEquals(3, e.violations().size(), e.getMessage());
    }

    @Test
    void invalidGroupOrRequirementsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new VisitorGroup(List.of(), null));
        assertThrows(IllegalArgumentException.class, () -> Participant.of(-1, 100));
        assertThrows(IllegalArgumentException.class, () -> new GroupSize(5, 2));
        assertThrows(IllegalArgumentException.class, () -> Version.first("X", Duration.ofHours(1), BigDecimal.ONE,
                List.of(), List.of(new MinAge(18), new MaxAge(10))), "min wiek > max wiek");
        assertThrows(IllegalArgumentException.class, () -> Version.first("X", Duration.ofHours(1), BigDecimal.ONE,
                List.of(), List.of(new MinAge(5), new MinAge(8))), "to samo wymaganie dwa razy");
    }
}
