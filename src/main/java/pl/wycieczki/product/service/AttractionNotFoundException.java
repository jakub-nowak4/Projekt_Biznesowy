package pl.wycieczki.product.service;

import pl.wycieczki.product.domain.AttractionId;

/** Brak atrakcji o podanym ID. API zamienia go na HTTP 404 Not Found. */
public class AttractionNotFoundException extends RuntimeException {

    public AttractionNotFoundException(AttractionId id) {
        super("Nie ma atrakcji o ID " + id);
    }
}
