package pl.wycieczki.product.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Uczestnik grupy zwiedzającej.
 *
 * @param age      wiek w latach
 * @param heightCm wzrost w cm; null = nie podano (wtedy nie przejdzie wymagania wzrostu)
 * @param needs    szczególne potrzeby, np. wózek
 */
public record Participant(int age, Integer heightCm, Set<Need> needs) {

    public static final int ADULT_AGE = 18;

    public Participant {
        if (age < 0 || age > 120) {
            throw new IllegalArgumentException("Wiek uczestnika musi być z zakresu 0–120, podano: " + age);
        }
        if (heightCm != null && (heightCm < 30 || heightCm > 250)) {
            throw new IllegalArgumentException("Wzrost uczestnika musi być z zakresu 30–250 cm, podano: " + heightCm);
        }
        needs = needs == null || needs.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(needs));
    }

    public static Participant of(int age, Integer heightCm, Need... needs) {
        return new Participant(age, heightCm, needs.length == 0 ? Set.of() : EnumSet.of(needs[0], needs));
    }

    public boolean isAdult() {
        return age >= ADULT_AGE;
    }

    public boolean has(Need need) {
        return needs.contains(need);
    }
}
