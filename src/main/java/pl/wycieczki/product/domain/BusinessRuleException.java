package pl.wycieczki.product.domain;

/** Złamana reguła biznesowa, np. zakup wycofanej atrakcji. API zamienia go na HTTP 409 Conflict. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
