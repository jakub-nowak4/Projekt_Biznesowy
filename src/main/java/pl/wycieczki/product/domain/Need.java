package pl.wycieczki.product.domain;

/** Szczególne potrzeby uczestnika (niepełnosprawność, ograniczenia), które atrakcja musi uwzględnić. */
public enum Need {
    WHEELCHAIR("osób na wózku"),
    LIMITED_MOBILITY("osób z ograniczoną sprawnością ruchową"),
    BLIND("osób niewidomych i niedowidzących"),
    DEAF("osób niesłyszących i niedosłyszących");

    private final String label;

    Need(String label) {
        this.label = label;
    }

    /** Opis w dopełniaczu, do zdań typu "nieprzystosowana dla: osób na wózku". */
    public String label() {
        return label;
    }
}
