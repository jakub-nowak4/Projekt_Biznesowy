package pl.wycieczki.product.service;

/** Brak szukanego obiektu (atrakcji, pakietu). API zamienia go na HTTP 404 Not Found. */
public abstract class NotFoundException extends RuntimeException {

    protected NotFoundException(String message) {
        super(message);
    }
}
