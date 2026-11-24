package pl.wycieczki.product.api;

import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.FeatureType;
import pl.wycieczki.product.domain.Need;
import pl.wycieczki.product.domain.OfferingPeriod;
import pl.wycieczki.product.domain.Requirement;
import pl.wycieczki.product.domain.Requirement.AdultSupervision;
import pl.wycieczki.product.domain.Requirement.GroupSize;
import pl.wycieczki.product.domain.Requirement.MaxAge;
import pl.wycieczki.product.domain.Requirement.MinAge;
import pl.wycieczki.product.domain.Requirement.MinHeight;
import pl.wycieczki.product.domain.Requirement.NotAdaptedFor;
import pl.wycieczki.product.domain.Version;
import pl.wycieczki.product.domain.VersionTree;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Obiekty przesyłane przez REST (JSON) dla atrakcji. Oddzielone od domeny, żeby zmiana API
 * nie wymuszała zmian w klasach archetypu i odwrotnie.
 */
public final class AttractionDtos {

    private AttractionDtos() {
    }

    // ---------------------------------------------------------------- żądania

    /**
     * Przykład:
     * <pre>
     * {"name":"Wawel","durationMinutes":120,"price":120,"features":{"język":["PL","EN"]},
     *  "requirements":{"maxGroupSize":30,"minGroupSize":1},
     *  "salesFrom":"2026-01-01",
     *  "offering":{"days":["TUESDAY","WEDNESDAY"],"opensAt":"09:30","closesAt":"17:00"}}
     * </pre>
     * requirements i offering są opcjonalne (brak = bez wymagań / codziennie bez ograniczeń).
     */
    public record CreateAttractionRequest(String name, Integer durationMinutes, BigDecimal price,
                                          Map<String, List<String>> features, RequirementsDto requirements,
                                          LocalDate salesFrom, LocalDate salesTo, OfferingDto offering) {
    }

    public record RestoreRequest(LocalDate salesFrom, LocalDate salesTo) {
    }

    public record ChangePriceRequest(BigDecimal price) {
    }

    /**
     * Nowa wersja w drzewie. basedOn = numer wersji-rodzica (domyślnie bieżąca).
     * Pola null są dziedziczone z rodzica. activate (domyślnie true) = od razu sprzedawaj.
     */
    public record NewVersionRequest(Integer basedOn, String name, Integer durationMinutes, BigDecimal price,
                                    Map<String, List<String>> features, RequirementsDto requirements,
                                    Boolean activate) {
    }

    // ---------------------------------------------------------------- wspólne

    /**
     * Wymagania wobec grupy. Wszystkie pola opcjonalne. W odpowiedzi dochodzą opisy po polsku.
     * Przykład: {"minAge":8,"minHeightCm":130,"notAdaptedFor":["WHEELCHAIR"],"adultSupervisionUnderAge":14}
     */
    public record RequirementsDto(Integer minAge, Integer maxAge, Integer minHeightCm,
                                  Integer minGroupSize, Integer maxGroupSize, Set<Need> notAdaptedFor,
                                  Integer adultSupervisionUnderAge, List<String> descriptions) {

        List<Requirement> toDomain() {
            List<Requirement> result = new ArrayList<>();
            if (minAge != null) {
                result.add(new MinAge(minAge));
            }
            if (maxAge != null) {
                result.add(new MaxAge(maxAge));
            }
            if (minHeightCm != null) {
                result.add(new MinHeight(minHeightCm));
            }
            if (minGroupSize != null || maxGroupSize != null) {
                if (minGroupSize == null || maxGroupSize == null) {
                    throw new IllegalArgumentException("Podaj oba pola: minGroupSize i maxGroupSize");
                }
                result.add(new GroupSize(minGroupSize, maxGroupSize));
            }
            if (notAdaptedFor != null && !notAdaptedFor.isEmpty()) {
                result.add(new NotAdaptedFor(notAdaptedFor));
            }
            if (adultSupervisionUnderAge != null) {
                result.add(new AdultSupervision(adultSupervisionUnderAge));
            }
            return result;
        }

        static RequirementsDto from(List<Requirement> requirements) {
            Integer minAge = null, maxAge = null, minHeight = null, minGroup = null, maxGroup = null, supervision = null;
            Set<Need> notAdapted = Set.of();
            for (Requirement requirement : requirements) {
                // switch po typie "sealed": kompilator sprawdza, że obsłużono każde wymaganie
                switch (requirement) {
                    case MinAge r -> minAge = r.years();
                    case MaxAge r -> maxAge = r.years();
                    case MinHeight r -> minHeight = r.cm();
                    case GroupSize r -> {
                        minGroup = r.min();
                        maxGroup = r.max();
                    }
                    case NotAdaptedFor r -> notAdapted = r.needs();
                    case AdultSupervision r -> supervision = r.underAge();
                }
            }
            return new RequirementsDto(minAge, maxAge, minHeight, minGroup, maxGroup, notAdapted, supervision,
                    requirements.stream().map(Requirement::describe).toList());
        }
    }

    /**
     * Okres oferowania (kiedy atrakcja się odbywa). Wszystkie pola opcjonalne.
     * Przykład: {"from":"2027-04-01","to":"2027-11-01","days":["SATURDAY","SUNDAY"],"opensAt":"10:00","closesAt":"19:00"}
     */
    public record OfferingDto(LocalDate from, LocalDate to, List<DayOfWeek> days,
                              LocalTime opensAt, LocalTime closesAt, String description) {

        OfferingPeriod toDomain() {
            return new OfferingPeriod(from, to, days == null ? Set.of() : Set.copyOf(days), opensAt, closesAt);
        }

        static OfferingDto from(OfferingPeriod o) {
            return new OfferingDto(o.from(), o.to(), o.days().stream().sorted().toList(), o.opensAt(), o.closesAt(),
                    o.toString());
        }
    }

    // ---------------------------------------------------------------- odpowiedzi

    public record VersionResponse(int number, Integer parent, boolean current, String name, long durationMinutes,
                                  BigDecimal price, Map<String, List<String>> features,
                                  RequirementsDto requirements) {

        static VersionResponse from(Attraction a, Version v) {
            Map<String, List<String>> features = new LinkedHashMap<>();
            for (FeatureType f : v.features()) {
                features.put(f.name(), f.allowedValues().stream().sorted().toList());
            }
            return new VersionResponse(v.number(), v.parent(), a.versionTree().isCurrent(v.number()), v.name(),
                    v.duration().toMinutes(), v.price(), features, RequirementsDto.from(v.requirements()));
        }
    }

    /** Węzeł drzewa wersji z dziećmi (gałęziami). */
    public record VersionNodeResponse(int number, boolean current, String name, long durationMinutes,
                                      BigDecimal price, List<VersionNodeResponse> children) {

        static VersionNodeResponse from(VersionTree tree, Version v) {
            List<VersionNodeResponse> children = tree.children(v.number()).stream()
                    .map(child -> from(tree, child)).toList();
            return new VersionNodeResponse(v.number(), tree.isCurrent(v.number()), v.name(),
                    v.duration().toMinutes(), v.price(), children);
        }
    }

    public record AttractionResponse(UUID id, String status, LocalDate salesFrom, LocalDate salesTo,
                                     OfferingDto offering, int versionCount, VersionResponse current) {

        static AttractionResponse from(Attraction a) {
            return new AttractionResponse(a.id().value(), a.status().name(),
                    a.salesPeriod().from(), a.salesPeriod().to(), OfferingDto.from(a.offering()),
                    a.versions().size(), VersionResponse.from(a, a.current()));
        }
    }

    // ---------------------------------------------------------------- pomocnicze

    static List<FeatureType> toFeatureTypes(Map<String, List<String>> features) {
        if (features == null) {
            return null;
        }
        return features.entrySet().stream()
                .map(e -> new FeatureType(e.getKey(), e.getValue() == null ? null : new HashSet<>(e.getValue())))
                .toList();
    }

    static Duration minutes(Integer minutes) {
        return minutes == null ? null : Duration.ofMinutes(minutes);
    }
}
