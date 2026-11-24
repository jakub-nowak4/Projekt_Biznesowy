package pl.wycieczki.product.domain;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

/**
 * Grupa zwiedzająca i jej MOŻLIWOŚCI. Opisuje, kto jedzie i na ile grupę stać:
 * <ul>
 *   <li>uczestnicy: wiek, wzrost, szczególne potrzeby (np. wózek),</li>
 *   <li>liczebność grupy,</li>
 *   <li>ile czasu dziennie grupa jest w stanie zwiedzać (np. z małymi dziećmi najwyżej 4 h).</li>
 * </ul>
 * Atrakcja porównuje swoje wymagania ({@link Requirement}) z tymi możliwościami.
 *
 * @param participants uczestnicy (co najmniej jeden)
 * @param maxDailyTime ile grupa może zwiedzać jednego dnia; null = bez ograniczenia
 */
public record VisitorGroup(List<Participant> participants, Duration maxDailyTime) {

    public VisitorGroup {
        if (participants == null || participants.isEmpty()) {
            throw new IllegalArgumentException("Grupa musi mieć co najmniej jednego uczestnika");
        }
        participants = List.copyOf(participants);
        if (maxDailyTime != null && (maxDailyTime.isZero() || maxDailyTime.isNegative())) {
            throw new IllegalArgumentException("Dzienny limit zwiedzania grupy musi być dodatni");
        }
    }

    public static VisitorGroup of(Participant... participants) {
        return new VisitorGroup(List.of(participants), null);
    }

    /** n dorosłych bez szczególnych potrzeb i bez limitu czasu. */
    public static VisitorGroup adults(int n) {
        return new VisitorGroup(Collections.nCopies(n, Participant.of(30, 175)), null);
    }

    public VisitorGroup withMaxDailyTime(Duration limit) {
        return new VisitorGroup(participants, limit);
    }

    public int size() {
        return participants.size();
    }

    public int youngestAge() {
        return participants.stream().mapToInt(Participant::age).min().orElseThrow();
    }

    public int oldestAge() {
        return participants.stream().mapToInt(Participant::age).max().orElseThrow();
    }

    public boolean hasAdult() {
        return participants.stream().anyMatch(Participant::isAdult);
    }

    public long countWith(Need need) {
        return participants.stream().filter(p -> p.has(need)).count();
    }

    public long countYoungerThan(int age) {
        return participants.stream().filter(p -> p.age() < age).count();
    }

    public long countShorterThan(int cm) {
        return participants.stream().filter(p -> p.heightCm() != null && p.heightCm() < cm).count();
    }

    public long countWithoutHeight() {
        return participants.stream().filter(p -> p.heightCm() == null).count();
    }

    /** Czy grupa da radę zwiedzać tyle czasu jednego dnia. */
    public boolean canSpend(Duration time) {
        return maxDailyTime == null || time.compareTo(maxDailyTime) <= 0;
    }
}
