package pl.wycieczki.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.FeatureType;
import pl.wycieczki.product.domain.SalesPeriod;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.service.CatalogService;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/** Przykładowe atrakcje ładowane przy starcie, żeby od razu było co pokazać. */
@Component
public class SampleData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleData.class);

    private final CatalogService catalog;

    public SampleData(CatalogService catalog) {
        this.catalog = catalog;
    }

    @Override
    public void run(String... args) {
        Attraction wawel = catalog.create(
                Version.first("Wawel z przewodnikiem", Duration.ofHours(2), new BigDecimal("120"),
                        List.of(FeatureType.of("język", "PL", "EN"))),
                new SalesPeriod(LocalDate.of(2026, 1, 1), null));
        catalog.publish(wawel.id());

        Attraction fair = catalog.create(
                Version.first("Jarmark świąteczny", Duration.ofHours(3), new BigDecimal("60"), List.of()),
                new SalesPeriod(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 24)));
        catalog.publish(fair.id());

        Attraction mine = catalog.create(
                Version.first("Kopalnia Soli Wieliczka", Duration.ofHours(3), new BigDecimal("150"),
                        List.of(FeatureType.of("język", "PL", "EN", "DE"))),
                new SalesPeriod(LocalDate.of(2026, 1, 1), null)); // zostaje szkicem (DRAFT)

        log.info("Przykładowe atrakcje: Wawel={}, Jarmark={}, Kopalnia (szkic)={}", wawel.id(), fair.id(), mine.id());
    }
}
