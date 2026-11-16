package pl.wycieczki.product.repository;

import pl.wycieczki.product.domain.Attraction;
import pl.wycieczki.product.domain.AttractionId;

import java.util.List;
import java.util.Optional;

/**
 * Przechowywanie atrakcji. Serwis zależy tylko od tego interfejsu,
 * więc implementację w pamięci można później podmienić na bazę danych (np. Spring Data JPA).
 * Nie ma metody delete: atrakcji się nie usuwa.
 */
public interface AttractionRepository {

    void save(Attraction attraction);

    Optional<Attraction> findById(AttractionId id);

    List<Attraction> findAll();
}
