package pl.wycieczki.product.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * [Archetyp: ProductIdentifier] Tożsamość atrakcji: unikalna i niezmienna.
 * Inne moduły (Inventory, Ordering) znają atrakcję tylko przez to ID.
 */
public record AttractionId(UUID value) {

    public AttractionId {
        Objects.requireNonNull(value, "ID jest wymagane");
    }

    public static AttractionId newId() {
        return new AttractionId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
