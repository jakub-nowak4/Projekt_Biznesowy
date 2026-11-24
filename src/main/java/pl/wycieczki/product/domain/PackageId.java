package pl.wycieczki.product.domain;

import java.util.Objects;
import java.util.UUID;

/** Tożsamość pakietu wycieczek: unikalna i niezmienna. */
public record PackageId(UUID value) {

    public PackageId {
        Objects.requireNonNull(value, "ID jest wymagane");
    }

    public static PackageId newId() {
        return new PackageId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
