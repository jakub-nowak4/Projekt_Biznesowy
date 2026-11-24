package pl.wycieczki.product.api;

import pl.wycieczki.product.domain.AttractionId;
import pl.wycieczki.product.domain.AttractionRelation;
import pl.wycieczki.product.domain.AttractionRelations;
import pl.wycieczki.product.domain.RelationType;

import java.util.UUID;
import java.util.function.Function;

/** Obiekty JSON dla relacji między atrakcjami. */
public final class RelationDtos {

    private RelationDtos() {
    }

    /** Przykład: {"from":"<id kolacji>","to":"<id kopalni>","type":"REQUIRES"} = kolacja wymaga kopalni. */
    public record RelationRequest(UUID from, UUID to, RelationType type) {

        AttractionId fromId() {
            return id(from, "from");
        }

        AttractionId toId() {
            return id(to, "to");
        }

        RelationType requiredType() {
            if (type == null) {
                throw new IllegalArgumentException("Pole type jest wymagane (REQUIRES, EXCLUDES, COMPLEMENTS)");
            }
            return type;
        }

        private static AttractionId id(UUID value, String field) {
            if (value == null) {
                throw new IllegalArgumentException("Pole " + field + " jest wymagane");
            }
            return new AttractionId(value);
        }
    }

    /** Relacja w całości, np. "Kolacja w Komnacie Solnej wymaga Kopalnia Soli Wieliczka". */
    public record RelationResponse(UUID from, String fromName, UUID to, String toName, RelationType type,
                                   boolean symmetric, String description) {

        static RelationResponse from(AttractionRelation r, Function<AttractionId, String> nameOf) {
            return new RelationResponse(r.from().value(), nameOf.apply(r.from()), r.to().value(),
                    nameOf.apply(r.to()), r.type(), r.type().symmetric(), AttractionRelations.describe(r, nameOf));
        }
    }

    /**
     * Relacja widziana od strony jednej atrakcji.
     * direction: OUTGOING (ta atrakcja jest źródłem relacji asymetrycznej),
     * INCOMING (jest celem relacji asymetrycznej), BOTH (relacja symetryczna).
     */
    public record RelatedResponse(UUID attractionId, String name, RelationType type, String direction,
                                  String description) {

        static RelatedResponse from(AttractionId self, AttractionRelation r, Function<AttractionId, String> nameOf) {
            AttractionId other = r.other(self);
            String direction;
            String label;
            if (r.type().symmetric()) {
                direction = "BOTH";
                label = r.type().label();
            } else if (r.from().equals(self)) {
                direction = "OUTGOING";
                label = r.type().label();
            } else {
                direction = "INCOMING";
                label = r.type().inverseLabel();
            }
            return new RelatedResponse(other.value(), nameOf.apply(other), r.type(), direction,
                    label + ": " + nameOf.apply(other));
        }
    }
}
