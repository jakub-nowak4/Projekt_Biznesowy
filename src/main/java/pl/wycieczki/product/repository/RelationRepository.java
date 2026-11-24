package pl.wycieczki.product.repository;

import pl.wycieczki.product.domain.AttractionRelations;

/**
 * Przechowywanie grafu relacji między atrakcjami. Graf jest jeden dla całego katalogu,
 * bo reguły spójności (np. sprzeczne relacje) dotyczą wszystkich relacji naraz.
 */
public interface RelationRepository {

    AttractionRelations load();

    void save(AttractionRelations relations);
}
