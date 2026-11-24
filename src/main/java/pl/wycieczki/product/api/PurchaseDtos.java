package pl.wycieczki.product.api;

import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.Need;
import pl.wycieczki.product.domain.Participant;
import pl.wycieczki.product.domain.Snapshot;
import pl.wycieczki.product.domain.TripSnapshot;
import pl.wycieczki.product.domain.VisitorGroup;
import pl.wycieczki.product.service.ItemOrder;
import pl.wycieczki.product.service.Suitability;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Obiekty JSON dla zakupów: grupa zwiedzająca, pojedynczy zakup, wycieczka, pakiet, "paragony". */
public final class PurchaseDtos {

    private PurchaseDtos() {
    }

    // ---------------------------------------------------------------- grupa

    /** Przykład: {"age": 9, "heightCm": 135, "needs": ["WHEELCHAIR"]}; heightCm i needs opcjonalne. */
    public record ParticipantDto(Integer age, Integer heightCm, Set<Need> needs) {

        Participant toDomain() {
            if (age == null) {
                throw new IllegalArgumentException("Podaj wiek każdego uczestnika");
            }
            return new Participant(age, heightCm, needs);
        }
    }

    /**
     * Grupa i jej możliwości. maxDailyMinutes (opcjonalne) = ile grupa da radę zwiedzać jednego dnia.
     * Przykład: {"participants":[{"age":40,"heightCm":180},{"age":9,"heightCm":135}],"maxDailyMinutes":300}
     */
    public record GroupDto(List<ParticipantDto> participants, Integer maxDailyMinutes) {

        VisitorGroup toDomain() {
            if (participants == null || participants.isEmpty()) {
                throw new IllegalArgumentException("Grupa musi mieć co najmniej jednego uczestnika");
            }
            return new VisitorGroup(participants.stream().map(ParticipantDto::toDomain).toList(),
                    maxDailyMinutes == null ? null : Duration.ofMinutes(maxDailyMinutes));
        }

        static VisitorGroup required(GroupDto group) {
            if (group == null) {
                throw new IllegalArgumentException("Pole group (grupa zwiedzająca) jest wymagane");
            }
            return group.toDomain();
        }
    }

    // ---------------------------------------------------------------- żądania

    /**
     * Zakup jednej atrakcji. Przykład:
     * <pre>
     * {"versionSeen":1,"features":{"język":"PL"},"group":{"participants":[{"age":30}]},
     *  "purchaseDate":"2026-11-25","visitDate":"2026-12-01","startTime":"10:00"}
     * </pre>
     * purchaseDate domyślnie dzisiaj, visitDate domyślnie = purchaseDate, startTime opcjonalne.
     */
    public record PurchaseRequest(Integer versionSeen, Map<String, String> features, GroupDto group,
                                  LocalDate purchaseDate, LocalDate visitDate, LocalTime startTime) {
    }

    /** Pozycja wycieczki / pakietu. visitDate domyślnie = data zakupu. */
    public record TripItemRequest(UUID attractionId, Integer versionSeen, Map<String, String> features,
                                  LocalDate visitDate, LocalTime startTime) {

        ItemOrder toOrder() {
            if (attractionId == null || versionSeen == null) {
                throw new IllegalArgumentException("Każda pozycja wymaga pól attractionId i versionSeen");
            }
            return new ItemOrder(new AttractionId(attractionId), versionSeen, features, visitDate, startTime);
        }
    }

    /** Zakup wycieczki (kilku atrakcji razem) albo pakietu. */
    public record TripPurchaseRequest(List<TripItemRequest> items, GroupDto group, LocalDate purchaseDate) {

        List<ItemOrder> orders() {
            if (items == null || items.isEmpty()) {
                throw new IllegalArgumentException("Pole items musi zawierać co najmniej jedną atrakcję");
            }
            return items.stream().map(TripItemRequest::toOrder).toList();
        }
    }

    /** Dopasowanie atrakcji do grupy; visitDate opcjonalne. */
    public record SuitabilityRequest(GroupDto group, LocalDate visitDate) {
    }

    // ---------------------------------------------------------------- odpowiedzi

    public record SnapshotResponse(UUID attractionId, int version, String name, BigDecimal unitPrice,
                                   int participants, BigDecimal totalPrice, Map<String, String> chosenFeatures,
                                   LocalDate boughtOn, LocalDate visitDate, LocalTime startTime, LocalTime endTime,
                                   long durationMinutes) {

        static SnapshotResponse from(Snapshot s) {
            return new SnapshotResponse(s.attractionId().value(), s.version(), s.name(), s.unitPrice(),
                    s.participants(), s.totalPrice(), s.chosenFeatures(), s.boughtOn(), s.visitDate(),
                    s.startTime(), s.endTime(), s.duration().toMinutes());
        }
    }

    public record TripSnapshotResponse(UUID packageId, String packageName, List<SnapshotResponse> items,
                                       LocalDate boughtOn, BigDecimal subtotal, BigDecimal discountPercent,
                                       BigDecimal total) {

        static TripSnapshotResponse from(TripSnapshot s) {
            return new TripSnapshotResponse(s.packageId() == null ? null : s.packageId().value(), s.packageName(),
                    s.items().stream().map(SnapshotResponse::from).toList(), s.boughtOn(), s.subtotal(),
                    s.discountPercent(), s.total());
        }
    }

    public record SuitabilityResponse(UUID attractionId, String name, boolean suitable, List<String> problems) {

        static SuitabilityResponse from(Suitability s) {
            return new SuitabilityResponse(s.attraction().id().value(), s.attraction().name(), s.suitable(),
                    s.problems());
        }
    }
}
