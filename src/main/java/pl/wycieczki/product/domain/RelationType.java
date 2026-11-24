package pl.wycieczki.product.domain;

/**
 * Rodzaj relacji między atrakcjami.
 * <p>
 * SYMETRYCZNA działa w obie strony: "A wyklucza B" znaczy to samo co "B wyklucza A".
 * ASYMETRYCZNA działa tylko w jedną stronę: "kolacja w kopalni WYMAGA zwiedzania kopalni",
 * ale zwiedzanie kopalni nie wymaga kolacji. Dla relacji asymetrycznej strona przeciwna
 * ma inną nazwę ("jest wymagana przez").
 */
public enum RelationType {

    /** A wymaga B: A można kupić tylko w tej samej wycieczce co B. ASYMETRYCZNA. */
    REQUIRES(false, "wymaga", "jest wymagana przez"),

    /** A i B wykluczają się: nie można ich kupić w jednej wycieczce. Symetryczna. */
    EXCLUDES(true, "wyklucza się z", "wyklucza się z"),

    /** A i B dobrze się uzupełniają: polecamy je razem (tylko informacja, nic nie blokuje). Symetryczna. */
    COMPLEMENTS(true, "uzupełnia się z", "uzupełnia się z");

    private final boolean symmetric;
    private final String label;
    private final String inverseLabel;

    RelationType(boolean symmetric, String label, String inverseLabel) {
        this.symmetric = symmetric;
        this.label = label;
        this.inverseLabel = inverseLabel;
    }

    public boolean symmetric() {
        return symmetric;
    }

    /** Opis od strony źródła, np. "wymaga". */
    public String label() {
        return label;
    }

    /** Opis od strony celu, np. "jest wymagana przez". Dla symetrycznych taki sam jak label. */
    public String inverseLabel() {
        return inverseLabel;
    }
}
