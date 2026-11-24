package pl.wycieczki.product.service;

import pl.wycieczki.product.domain.PackageId;

/** Brak pakietu o podanym ID. API zamienia go na HTTP 404 Not Found. */
public class PackageNotFoundException extends NotFoundException {

    public PackageNotFoundException(PackageId id) {
        super("Nie ma pakietu o ID " + id);
    }
}
