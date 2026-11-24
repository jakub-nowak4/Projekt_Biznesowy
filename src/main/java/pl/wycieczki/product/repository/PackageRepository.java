package pl.wycieczki.product.repository;

import pl.wycieczki.product.domain.PackageId;
import pl.wycieczki.product.domain.TourPackage;

import java.util.List;
import java.util.Optional;

/** Przechowywanie pakietów wycieczek. */
public interface PackageRepository {

    void save(TourPackage tourPackage);

    Optional<TourPackage> findById(PackageId id);

    List<TourPackage> findAll();
}
