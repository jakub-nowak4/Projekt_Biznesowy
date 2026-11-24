package pl.wycieczki.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.ComponentGroup;
import pl.wycieczki.product.domain.FeatureType;
import pl.wycieczki.product.domain.Need;
import pl.wycieczki.product.domain.OfferingPeriod;
import pl.wycieczki.product.domain.RelationType;
import pl.wycieczki.product.domain.Requirement.AdultSupervision;
import pl.wycieczki.product.domain.Requirement.GroupSize;
import pl.wycieczki.product.domain.Requirement.MinAge;
import pl.wycieczki.product.domain.Requirement.MinHeight;
import pl.wycieczki.product.domain.Requirement.NotAdaptedFor;
import pl.wycieczki.product.domain.SalesPeriod;
import pl.wycieczki.product.domain.TourPackage;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.service.CatalogService;
import pl.wycieczki.product.service.PackageService;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Przykładowe dane ładowane przy starcie, żeby od razu było co pokazać:
 * <ul>
 *   <li>Wawel – wt–nd 9:30–17:00 (okres oferowania z dniami i godzinami),</li>
 *   <li>Jarmark – sezonowy: sprzedaż i oferowanie tylko w grudniu,</li>
 *   <li>Kopalnia – nieprzystosowana dla wózków, dzieci tylko z dorosłym,</li>
 *   <li>Kolacja w Komnacie Solnej – tylko pt–sob wieczorem, 18+, WYMAGA kopalni (relacja asymetryczna),</li>
 *   <li>Park linowy – bilety już w sprzedaży, ale działa od kwietnia; wiek, wzrost, liczebność,</li>
 *   <li>Fabryka Schindlera – szkic,</li>
 *   <li>pakiet "Kraków w jeden dzień" z grupami składników i rabatem 10%.</li>
 * </ul>
 */
@Component
public class SampleData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleData.class);
    private static final SalesPeriod FROM_2026 = new SalesPeriod(LocalDate.of(2026, 1, 1), null);

    private final CatalogService catalog;
    private final PackageService packages;

    public SampleData(CatalogService catalog, PackageService packages) {
        this.catalog = catalog;
        this.packages = packages;
    }

    @Override
    public void run(String... args) {
        Attraction wawel = active(
                Version.first("Wawel z przewodnikiem", Duration.ofHours(2), new BigDecimal("120"),
                        List.of(FeatureType.of("język", "PL", "EN")), List.of(new GroupSize(1, 30))),
                FROM_2026,
                new OfferingPeriod(null, null, EnumSet.range(DayOfWeek.TUESDAY, DayOfWeek.SUNDAY),
                        LocalTime.of(9, 30), LocalTime.of(17, 0)));

        LocalDate fairStart = LocalDate.of(2026, 11, 20);
        LocalDate fairEnd = LocalDate.of(2026, 12, 24);
        Attraction fair = active(
                Version.first("Jarmark świąteczny", Duration.ofHours(3), new BigDecimal("60"), List.of()),
                new SalesPeriod(fairStart, fairEnd),
                new OfferingPeriod(fairStart, fairEnd, Set.of(), LocalTime.of(10, 0), LocalTime.of(21, 0)));

        Attraction mine = active(
                Version.first("Kopalnia Soli Wieliczka", Duration.ofHours(3), new BigDecimal("150"),
                        List.of(FeatureType.of("język", "PL", "EN", "DE")),
                        List.of(NotAdaptedFor.of(Need.WHEELCHAIR), new AdultSupervision(16))),
                FROM_2026,
                OfferingPeriod.daily(LocalTime.of(8, 0), LocalTime.of(19, 0)));

        Attraction dinner = active(
                Version.first("Kolacja w Komnacie Solnej", Duration.ofMinutes(150), new BigDecimal("220"),
                        List.of(), List.of(new MinAge(18))),
                FROM_2026,
                new OfferingPeriod(null, null, EnumSet.of(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
                        LocalTime.of(18, 0), LocalTime.of(22, 0)));

        Attraction ropePark = active(
                Version.first("Park linowy", Duration.ofHours(2), new BigDecimal("70"), List.of(),
                        List.of(new MinAge(8), new MinHeight(130), NotAdaptedFor.of(Need.WHEELCHAIR, Need.LIMITED_MOBILITY),
                                new AdultSupervision(14), new GroupSize(1, 12))),
                FROM_2026, // bilety można kupić już teraz...
                new OfferingPeriod(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 11, 1), Set.of(),
                        LocalTime.of(10, 0), LocalTime.of(19, 0))); // ...ale park działa od kwietnia

        Attraction schindler = catalog.create(
                Version.first("Fabryka Schindlera", Duration.ofHours(2), new BigDecimal("60"),
                        List.of(FeatureType.of("język", "PL", "EN"))),
                FROM_2026); // zostaje szkicem (DRAFT)

        // relacje: kolacja WYMAGA kopalni (ale kopalnia nie wymaga kolacji), Wawel i Jarmark się uzupełniają
        catalog.addRelation(dinner.id(), mine.id(), RelationType.REQUIRES);
        catalog.addRelation(wawel.id(), fair.id(), RelationType.COMPLEMENTS);

        TourPackage krakow = packages.create("Kraków w jeden dzień", new BigDecimal("10"), List.of(
                ComponentGroup.mandatory("Zwiedzanie", wawel.id()),
                new ComponentGroup("Popołudnie", List.of(mine.id(), fair.id()), 1, 1),
                new ComponentGroup("Wieczór", List.of(dinner.id()), 0, 1)));

        log.info("Przykładowe atrakcje: Wawel={}, Jarmark={}, Kopalnia={}, Kolacja={}, Park linowy={}, Schindler (szkic)={}",
                wawel.id(), fair.id(), mine.id(), dinner.id(), ropePark.id(), schindler.id());
        log.info("Przykładowy pakiet: {}={}", krakow.name(), krakow.id());
    }

    private Attraction active(Version first, SalesPeriod sales, OfferingPeriod offering) {
        Attraction attraction = catalog.create(first, sales, offering);
        catalog.publish(attraction.id());
        return attraction;
    }
}
