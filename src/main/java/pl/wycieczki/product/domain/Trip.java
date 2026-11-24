package pl.wycieczki.product.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Wycieczka: kilka atrakcji kupowanych razem przez jedną grupę. Pojedynczy zakup atrakcji
 * to wycieczka z jedną pozycją, więc reguły działają zawsze tak samo.
 * <p>
 * Tu spotykają się reguły MIĘDZY atrakcjami (reguły pojedynczej atrakcji są w {@link Attraction}):
 * <ol>
 *   <li>pakiet – wybór musi pasować do grup składników ({@link TourPackage}),</li>
 *   <li>relacje – "wymaga" (asymetryczna) i "wyklucza" ({@link AttractionRelations}),</li>
 *   <li>każda atrakcja – status, sprzedaż, oferowanie, wersja, cechy, wymagania wobec grupy,</li>
 *   <li>plan dnia – atrakcje tego samego dnia nie mogą na siebie nachodzić, a ich łączny
 *       czas trwania nie może przekroczyć dziennych możliwości grupy.</li>
 * </ol>
 * Wszystkie naruszenia z danego kroku zgłaszamy naraz.
 */
public final class Trip {

    private Trip() {
    }

    /**
     * @param tourPackage pakiet, z którego kupujemy; null = wycieczka złożona samodzielnie (bez rabatu)
     * @param nameOf      nazwy atrakcji do komunikatów (także tych spoza wycieczki)
     */
    public static TripSnapshot buy(List<TripItem> items, VisitorGroup group, LocalDate purchaseDate,
                                   AttractionRelations relations, Function<AttractionId, String> nameOf,
                                   TourPackage tourPackage) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Wycieczka musi mieć co najmniej jedną atrakcję");
        }
        if (group == null) {
            throw new IllegalArgumentException("Grupa zwiedzająca jest wymagana");
        }
        List<AttractionId> ids = items.stream().map(i -> i.attraction().id()).toList();
        Set<AttractionId> unique = new HashSet<>();
        for (AttractionId id : ids) {
            if (!unique.add(id)) {
                throw new BusinessRuleException(nameOf.apply(id) + " występuje w wycieczce więcej niż raz");
            }
        }

        // 1 + 2. skład wycieczki: pakiet i relacje
        List<String> problems = new ArrayList<>();
        if (tourPackage != null) {
            problems.addAll(tourPackage.checkSelection(ids, nameOf));
        }
        problems.addAll(relations.checkSelection(ids, nameOf));
        BusinessRuleException.throwIfAny(problems);

        // 3. każda atrakcja osobno
        List<Snapshot> snapshots = new ArrayList<>();
        for (TripItem item : items) {
            Attraction attraction = item.attraction();
            try {
                snapshots.add(attraction.buy(item.versionSeen(), item.features(), group, purchaseDate,
                        item.visitDate(), item.startTime()));
            } catch (BusinessRuleException e) {
                String prefix = items.size() > 1 ? attraction.name() + ": " : "";
                e.violations().forEach(v -> problems.add(prefix + v));
            }
        }
        BusinessRuleException.throwIfAny(problems);

        // 4. plan dnia
        problems.addAll(checkSchedule(snapshots, group));
        BusinessRuleException.throwIfAny(problems);

        return TripSnapshot.of(tourPackage, snapshots, purchaseDate);
    }

    /** Nakładanie się atrakcji tego samego dnia i dzienny limit czasu grupy. */
    static List<String> checkSchedule(List<Snapshot> snapshots, VisitorGroup group) {
        List<String> problems = new ArrayList<>();
        Map<LocalDate, List<Snapshot>> byDay = new TreeMap<>();
        for (Snapshot s : snapshots) {
            byDay.computeIfAbsent(s.visitDate(), d -> new ArrayList<>()).add(s);
        }
        byDay.forEach((day, list) -> {
            List<Snapshot> timed = list.stream().filter(s -> s.startTime() != null)
                    .sorted(Comparator.comparing(Snapshot::startTime)).toList();
            for (int i = 1; i < timed.size(); i++) {
                Snapshot previous = timed.get(i - 1);
                Snapshot next = timed.get(i);
                if (next.startTime().isBefore(previous.endTime())) {
                    problems.add(day + ": " + previous.name() + " (" + previous.startTime() + "–" + previous.endTime()
                            + ") nachodzi na " + next.name() + " (" + next.startTime() + "–" + next.endTime() + ")");
                }
            }
            Duration total = list.stream().map(Snapshot::duration).reduce(Duration.ZERO, Duration::plus);
            if (!group.canSpend(total)) {
                problems.add(day + ": atrakcje trwają łącznie " + Texts.duration(total)
                        + ", a grupa może zwiedzać najwyżej " + Texts.duration(group.maxDailyTime()) + " dziennie");
            }
        });
        return problems;
    }
}
