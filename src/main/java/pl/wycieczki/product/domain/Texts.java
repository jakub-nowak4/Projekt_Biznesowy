package pl.wycieczki.product.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.format.TextStyle;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Pomocnicze formatowanie komunikatów po polsku. */
final class Texts {

    static final Locale PL = Locale.of("pl");

    private Texts() {
    }

    /** 150 min -> "2 h 30 min", 120 min -> "2 h", 45 min -> "45 min". */
    static String duration(Duration d) {
        long hours = d.toHours();
        int minutes = d.toMinutesPart();
        if (hours == 0) {
            return minutes + " min";
        }
        return minutes == 0 ? hours + " h" : hours + " h " + minutes + " min";
    }

    static String day(DayOfWeek day) {
        return day.getDisplayName(TextStyle.FULL, PL);
    }

    /** Kolejne dni zwija do zakresu: [wt, śr, czw, pt, sob, nd] -> "wtorek–niedziela". */
    static String days(Collection<DayOfWeek> days) {
        List<DayOfWeek> sorted = days.stream().sorted().toList();
        boolean consecutive = sorted.getLast().getValue() - sorted.getFirst().getValue() == sorted.size() - 1;
        if (sorted.size() >= 3 && consecutive) {
            return day(sorted.getFirst()) + "–" + day(sorted.getLast());
        }
        return sorted.stream().map(Texts::day).collect(Collectors.joining(", "));
    }

    /** 1 -> "1 uczestnik", 3 -> "3 uczestników" (wystarczająco dobrze dla komunikatów). */
    static String participants(long count) {
        return count + (count == 1 ? " uczestnik" : " uczestników");
    }
}
