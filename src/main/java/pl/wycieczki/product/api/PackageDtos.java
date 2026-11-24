package pl.wycieczki.product.api;

import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.ComponentGroup;
import pl.wycieczki.product.domain.TourPackage;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Obiekty JSON dla pakietów wycieczek. */
public final class PackageDtos {

    private PackageDtos() {
    }

    /**
     * Grupa składników. min domyślnie 1, max domyślnie = max(min, 1).
     * Przykład: {"name":"Popołudnie","options":["<id>","<id>"],"min":1,"max":1}
     */
    public record ComponentGroupRequest(String name, List<UUID> options, Integer min, Integer max) {

        ComponentGroup toDomain() {
            int lower = min == null ? 1 : min;
            int upper = max == null ? Math.max(lower, 1) : max;
            List<AttractionId> ids = options == null ? List.of()
                    : options.stream().map(AttractionId::new).toList();
            return new ComponentGroup(name, ids, lower, upper);
        }
    }

    public record CreatePackageRequest(String name, BigDecimal discountPercent, List<ComponentGroupRequest> groups) {

        List<ComponentGroup> groupsToDomain() {
            return groups == null ? List.of() : groups.stream().map(ComponentGroupRequest::toDomain).toList();
        }
    }

    /** Atrakcja do wyboru w pakiecie: z bieżącą wersją i ceną, żeby klient wiedział, co wpisać w versionSeen. */
    public record OptionResponse(UUID attractionId, String name, int currentVersion, BigDecimal price, String status) {
    }

    public record ComponentGroupResponse(String name, int min, int max, List<OptionResponse> options) {
    }

    public record PackageResponse(UUID id, String name, BigDecimal discountPercent,
                                  List<ComponentGroupResponse> groups) {

        static PackageResponse from(TourPackage p, Function<AttractionId, Attraction> attractions) {
            List<ComponentGroupResponse> groups = p.groups().stream()
                    .map(g -> new ComponentGroupResponse(g.name(), g.min(), g.max(), g.options().stream()
                            .map(attractions)
                            .map(a -> new OptionResponse(a.id().value(), a.name(), a.current().number(),
                                    a.current().price(), a.status().name()))
                            .toList()))
                    .toList();
            return new PackageResponse(p.id().value(), p.name(), p.discountPercent(), groups);
        }
    }
}
