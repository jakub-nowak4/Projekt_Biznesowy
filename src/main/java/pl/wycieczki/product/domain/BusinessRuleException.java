package pl.wycieczki.product.domain;

import java.util.List;

/**
 * Złamana reguła biznesowa, np. zakup wycofanej atrakcji. API zamienia go na HTTP 409 Conflict.
 * Może nieść kilka naruszeń naraz (np. trzech uczestników nie spełnia wymagań), żeby klient
 * zobaczył wszystkie problemy w jednej odpowiedzi, a nie poprawiał je po jednym.
 */
public class BusinessRuleException extends RuntimeException {

    private final List<String> violations;

    public BusinessRuleException(String message) {
        super(message);
        this.violations = List.of(message);
    }

    public BusinessRuleException(List<String> violations) {
        super(String.join("; ", violations));
        this.violations = List.copyOf(violations);
    }

    /** Lista naruszeń (co najmniej jedno). */
    public List<String> violations() {
        return violations;
    }

    /** Rzuca wyjątek, jeśli lista naruszeń nie jest pusta. */
    public static void throwIfAny(List<String> violations) {
        if (!violations.isEmpty()) {
            throw new BusinessRuleException(violations);
        }
    }
}
