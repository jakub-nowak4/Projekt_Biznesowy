package pl.wycieczki.product.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Historia wersji atrakcji jako DRZEWO, a nie lista.
 * <p>
 * Każda wersja (poza korzeniem, czyli wersją 1) wskazuje rodzica, z którego powstała.
 * Z jednej wersji może wyjść kilka gałęzi, np.:
 * <pre>
 *   v1  50 zł
 *   ├── v2  65 zł            (podwyżka)
 *   └── v3  40 zł, 45 min    (wariant zimowy, krótszy rejs)
 *       └── v4  45 zł        (podwyżka wariantu zimowego)
 * </pre>
 * Dokładnie jedna wersja jest BIEŻĄCA, czyli sprzedawana. Można przełączyć się na dowolną
 * wersję z drzewa (np. wrócić z wariantu zimowego do letniego) bez utraty historii.
 * Numery są nadawane rosnąco, więc rodzic ma zawsze mniejszy numer i drzewo nie ma cykli.
 */
public final class VersionTree {

    private final TreeMap<Integer, Version> versions = new TreeMap<>();
    private int currentNumber;

    public VersionTree(Version root) {
        Objects.requireNonNull(root, "Pierwsza wersja jest wymagana");
        if (root.number() != 1 || !root.isRoot()) {
            throw new IllegalArgumentException("Pierwsza wersja musi mieć numer 1 i nie mieć rodzica");
        }
        versions.put(1, root);
        currentNumber = 1;
    }

    /**
     * Tworzy nową wersję jako dziecko wersji bazowej. Nie zmienia wersji bieżącej.
     *
     * @throws BusinessRuleException gdy nowa wersja niczego nie zmienia
     */
    public Version derive(int baseNumber, VersionChanges changes) {
        Version base = get(baseNumber);
        Version next = base.derive(nextNumber(), changes);
        if (next.sameTermsAs(base)) {
            throw new BusinessRuleException("Nowa wersja nie zmienia żadnych warunków wersji " + baseNumber);
        }
        versions.put(next.number(), next);
        return next;
    }

    /** Ustawia wersję bieżącą (sprzedawaną). */
    public void activate(int number) {
        get(number);
        if (number == currentNumber) {
            throw new BusinessRuleException("Wersja " + number + " jest już bieżąca");
        }
        currentNumber = number;
    }

    // ---------------------------------------------------------------- odczyt

    public Version current() {
        return versions.get(currentNumber);
    }

    public Version root() {
        return versions.get(1);
    }

    public Version get(int number) {
        Version version = versions.get(number);
        if (version == null) {
            throw new IllegalArgumentException("Atrakcja nie ma wersji " + number);
        }
        return version;
    }

    /** Wszystkie wersje w kolejności numerów. */
    public List<Version> all() {
        return List.copyOf(versions.values());
    }

    public int size() {
        return versions.size();
    }

    /** Bezpośrednie dzieci wersji (gałęzie z niej wychodzące). */
    public List<Version> children(int number) {
        get(number);
        return versions.values().stream().filter(v -> Objects.equals(v.parent(), number)).toList();
    }

    /** Ścieżka od korzenia do podanej wersji, np. [1, 3, 4]: z czego po kolei powstała. */
    public List<Version> lineage(int number) {
        List<Version> path = new ArrayList<>();
        Version version = get(number);
        while (version != null) {
            path.add(version);
            version = version.isRoot() ? null : versions.get(version.parent());
        }
        Collections.reverse(path);
        return path;
    }

    public boolean isCurrent(int number) {
        return number == currentNumber;
    }

    private int nextNumber() {
        return versions.lastKey() + 1;
    }
}
