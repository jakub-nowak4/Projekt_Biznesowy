package pl.wycieczki.product.domain;

/**
 * Cykl życia atrakcji: DRAFT -> ACTIVE -> WITHDRAWN -> (restore) ACTIVE.
 * Atrakcji nigdy się nie usuwa, bo ktoś mógł ją już kupić.
 */
public enum Status {
    /** Szkic: przygotowywana, nie można kupić. */
    DRAFT,
    /** W sprzedaży (jeśli dzień mieści się w okresie sprzedaży). */
    ACTIVE,
    /** Wycofana z oferty, ale nadal w katalogu. */
    WITHDRAWN
}
