package pl.wycieczki.product.domain;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Wymaganie atrakcji wobec grupy zwiedzającej: wiek, wzrost, niepełnosprawność, liczebność.
 * Każde wymaganie samo sprawdza grupę ({@link VisitorGroup}) i zwraca opis problemu.
 * <p>
 * Interfejs jest "sealed": wszystkie rodzaje wymagań są wymienione poniżej, więc kompilator
 * pilnuje, żeby API i diagramy obsłużyły każdy z nich. Nowe wymaganie = nowy rekord tutaj.
 */
public sealed interface Requirement {

    /** Pusty Optional = grupa spełnia wymaganie; inaczej opis, czego brakuje. */
    Optional<String> check(VisitorGroup group);

    /** Opis dla klienta, np. "od 8 lat". */
    String describe();

    // ---------------------------------------------------------------- wiek

    /** Wszyscy uczestnicy muszą mieć co najmniej tyle lat. */
    record MinAge(int years) implements Requirement {
        public MinAge {
            if (years < 1 || years > 120) {
                throw new IllegalArgumentException("Minimalny wiek musi być z zakresu 1–120");
            }
        }

        @Override
        public Optional<String> check(VisitorGroup group) {
            long tooYoung = group.countYoungerThan(years);
            return tooYoung == 0 ? Optional.empty() : Optional.of("Wymagany wiek od " + years + " lat – za młodych: "
                    + tooYoung + " (najmłodszy ma " + group.youngestAge() + ")");
        }

        @Override
        public String describe() {
            return "od " + years + " lat";
        }
    }

    /** Wszyscy uczestnicy muszą mieć najwyżej tyle lat (np. sala zabaw dla dzieci). */
    record MaxAge(int years) implements Requirement {
        public MaxAge {
            if (years < 1 || years > 120) {
                throw new IllegalArgumentException("Maksymalny wiek musi być z zakresu 1–120");
            }
        }

        @Override
        public Optional<String> check(VisitorGroup group) {
            return group.oldestAge() <= years ? Optional.empty()
                    : Optional.of("Atrakcja dla osób do " + years + " lat, a najstarszy uczestnik ma " + group.oldestAge());
        }

        @Override
        public String describe() {
            return "do " + years + " lat";
        }
    }

    /**
     * Dzieci poniżej podanego wieku tylko pod opieką dorosłego (18+) z tej samej grupy.
     * To wymaganie wobec CAŁEJ grupy, a nie pojedynczego uczestnika.
     */
    record AdultSupervision(int underAge) implements Requirement {
        public AdultSupervision {
            if (underAge < 1 || underAge > Participant.ADULT_AGE) {
                throw new IllegalArgumentException("Wiek opieki musi być z zakresu 1–" + Participant.ADULT_AGE);
            }
        }

        @Override
        public Optional<String> check(VisitorGroup group) {
            long children = group.countYoungerThan(underAge);
            return children == 0 || group.hasAdult() ? Optional.empty()
                    : Optional.of("Dzieci poniżej " + underAge + " lat tylko pod opieką dorosłego, a w grupie nie ma osoby 18+");
        }

        @Override
        public String describe() {
            return "dzieci poniżej " + underAge + " lat tylko z dorosłym";
        }
    }

    // ---------------------------------------------------------------- wzrost

    /** Wszyscy uczestnicy muszą mieć co najmniej tyle cm (np. park linowy). Brak wzrostu = niespełnione. */
    record MinHeight(int cm) implements Requirement {
        public MinHeight {
            if (cm < 50 || cm > 220) {
                throw new IllegalArgumentException("Minimalny wzrost musi być z zakresu 50–220 cm");
            }
        }

        @Override
        public Optional<String> check(VisitorGroup group) {
            long tooShort = group.countShorterThan(cm);
            long unknown = group.countWithoutHeight();
            if (tooShort == 0 && unknown == 0) {
                return Optional.empty();
            }
            StringBuilder text = new StringBuilder("Wymagany wzrost od " + cm + " cm –");
            if (tooShort > 0) {
                text.append(" za niskich: ").append(tooShort);
            }
            if (unknown > 0) {
                text.append(tooShort > 0 ? "," : "").append(" bez podanego wzrostu: ").append(unknown);
            }
            return Optional.of(text.toString());
        }

        @Override
        public String describe() {
            return "wzrost od " + cm + " cm";
        }
    }

    // ---------------------------------------------------------------- niepełnosprawność

    /** Atrakcja NIE jest przystosowana dla osób z podanymi potrzebami (np. schody, brak windy). */
    record NotAdaptedFor(Set<Need> needs) implements Requirement {
        public NotAdaptedFor {
            if (needs == null || needs.isEmpty()) {
                throw new IllegalArgumentException("Podaj co najmniej jedną potrzebę, dla której atrakcja nie jest przystosowana");
            }
            needs = Set.copyOf(EnumSet.copyOf(needs));
        }

        public static NotAdaptedFor of(Need first, Need... rest) {
            return new NotAdaptedFor(EnumSet.of(first, rest));
        }

        @Override
        public Optional<String> check(VisitorGroup group) {
            String problems = needs.stream().sorted()
                    .filter(need -> group.countWith(need) > 0)
                    .map(need -> need.label() + " (" + Texts.participants(group.countWith(need)) + ")")
                    .collect(Collectors.joining(", "));
            return problems.isEmpty() ? Optional.empty()
                    : Optional.of("Atrakcja nie jest przystosowana dla: " + problems);
        }

        @Override
        public String describe() {
            return "nieprzystosowana dla: " + needs.stream().sorted().map(Need::label).collect(Collectors.joining(", "));
        }
    }

    // ---------------------------------------------------------------- liczebność

    /** Liczba uczestników w grupie (np. łódka mieści 12 osób). */
    record GroupSize(int min, int max) implements Requirement {
        public GroupSize {
            if (min < 1 || max < min) {
                throw new IllegalArgumentException("Liczebność grupy: min co najmniej 1 i max nie mniejsze niż min");
            }
        }

        @Override
        public Optional<String> check(VisitorGroup group) {
            int size = group.size();
            return size >= min && size <= max ? Optional.empty()
                    : Optional.of("Grupa musi liczyć " + min + "–" + max + " osób, a liczy " + size);
        }

        @Override
        public String describe() {
            return "grupa " + min + "–" + max + " osób";
        }
    }
}
