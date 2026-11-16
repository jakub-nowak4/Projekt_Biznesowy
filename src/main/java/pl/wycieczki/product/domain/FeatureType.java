package pl.wycieczki.product.domain;

import java.util.Set;

/** [Archetyp: FeatureType] Cecha do wyboru przez klienta, np. język z wartościami PL / EN. */
public record FeatureType(String name, Set<String> allowedValues) {

    public FeatureType {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nazwa cechy jest wymagana");
        }
        if (allowedValues == null || allowedValues.isEmpty()) {
            throw new IllegalArgumentException("Cecha '" + name + "' musi mieć co najmniej jedną wartość");
        }
        allowedValues = Set.copyOf(allowedValues);
    }

    public static FeatureType of(String name, String... values) {
        return new FeatureType(name, Set.of(values));
    }

    public boolean allows(String value) {
        return allowedValues.contains(value);
    }
}
