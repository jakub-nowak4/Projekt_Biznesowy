package pl.wycieczki.product.domain;

import java.util.Objects;

/**
 * Jedna relacja między dwiema atrakcjami, np. "Kolacja w Komnacie Solnej WYMAGA Kopalni Soli".
 * Atrakcje znamy tylko przez ID, jak w archetypie.
 */
public record AttractionRelation(AttractionId from, AttractionId to, RelationType type) {

    public AttractionRelation {
        Objects.requireNonNull(from, "Atrakcja źródłowa jest wymagana");
        Objects.requireNonNull(to, "Atrakcja docelowa jest wymagana");
        Objects.requireNonNull(type, "Rodzaj relacji jest wymagany");
        if (from.equals(to)) {
            throw new IllegalArgumentException("Atrakcja nie może być w relacji sama ze sobą");
        }
    }

    /**
     * Postać kanoniczna: dla relacji symetrycznej kolejność atrakcji nie ma znaczenia,
     * więc ustawiamy je zawsze tak samo. Dzięki temu "A wyklucza B" i "B wyklucza A"
     * to ten sam obiekt (equals), a relacja asymetryczna zostaje bez zmian.
     */
    public AttractionRelation normalized() {
        if (type.symmetric() && from.value().compareTo(to.value()) > 0) {
            return new AttractionRelation(to, from, type);
        }
        return this;
    }

    public boolean involves(AttractionId id) {
        return from.equals(id) || to.equals(id);
    }

    /** Druga strona relacji, patrząc od podanej atrakcji. */
    public AttractionId other(AttractionId id) {
        return from.equals(id) ? to : from;
    }

    public boolean connects(AttractionId a, AttractionId b) {
        return (from.equals(a) && to.equals(b)) || (from.equals(b) && to.equals(a));
    }
}
