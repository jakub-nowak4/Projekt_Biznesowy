package pl.wycieczki.product.api;

import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.FeatureType;
import pl.wycieczki.product.domain.Snapshot;
import pl.wycieczki.product.domain.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Obiekty przesyłane przez REST (JSON). Oddzielone od domeny, żeby zmiana API
 * nie wymuszała zmian w klasach archetypu i odwrotnie.
 */
public final class AttractionDtos {

    private AttractionDtos() {
    }

    // ---------------------------------------------------------------- żądania

    /** Przykład: {"name":"Wawel","durationMinutes":120,"price":120,"features":{"język":["PL","EN"]},"salesFrom":"2026-01-01"} */
    public record CreateAttractionRequest(String name, Integer durationMinutes, BigDecimal price,
                                          Map<String, List<String>> features,
                                          LocalDate salesFrom, LocalDate salesTo) {
    }

    public record RestoreRequest(LocalDate salesFrom, LocalDate salesTo) {
    }

    public record ChangePriceRequest(BigDecimal price) {
    }

    /** Przykład: {"versionSeen":1,"features":{"język":"PL"},"date":"2026-12-01"}; date jest opcjonalne. */
    public record PurchaseRequest(Integer versionSeen, Map<String, String> features, LocalDate date) {
    }

    // ---------------------------------------------------------------- odpowiedzi

    public record VersionResponse(int number, String name, long durationMinutes, BigDecimal price,
                                  Map<String, List<String>> features) {

        static VersionResponse from(Version v) {
            Map<String, List<String>> features = new LinkedHashMap<>();
            for (FeatureType f : v.features()) {
                features.put(f.name(), f.allowedValues().stream().sorted().toList());
            }
            return new VersionResponse(v.number(), v.name(), v.duration().toMinutes(), v.price(), features);
        }
    }

    public record AttractionResponse(UUID id, String status, LocalDate salesFrom, LocalDate salesTo,
                                     int versionCount, VersionResponse current) {

        static AttractionResponse from(Attraction a) {
            return new AttractionResponse(a.id().value(), a.status().name(),
                    a.salesPeriod().from(), a.salesPeriod().to(),
                    a.versions().size(), VersionResponse.from(a.current()));
        }
    }

    public record SnapshotResponse(UUID attractionId, int version, String name, BigDecimal price,
                                   Map<String, String> chosenFeatures, LocalDate boughtOn) {

        static SnapshotResponse from(Snapshot s) {
            return new SnapshotResponse(s.attractionId().value(), s.version(), s.name(), s.price(),
                    s.chosenFeatures(), s.boughtOn());
        }
    }
}
