package pl.wycieczki.product.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pl.wycieczki.product.domain.BusinessRuleException;
import pl.wycieczki.product.service.AttractionNotFoundException;

/**
 * Zamienia wyjątki na odpowiedzi HTTP w standardowym formacie ProblemDetail (RFC 9457):
 * <pre>
 *   złe dane wejściowe        -> 400 Bad Request
 *   brak atrakcji             -> 404 Not Found
 *   złamana reguła biznesowa  -> 409 Conflict
 * </pre>
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException e) {
        return problem(HttpStatus.BAD_REQUEST, "Nieprawidłowe dane", e.getMessage());
    }

    @ExceptionHandler(AttractionNotFoundException.class)
    public ProblemDetail notFound(AttractionNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Nie znaleziono", e.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail conflict(BusinessRuleException e) {
        return problem(HttpStatus.CONFLICT, "Naruszona reguła biznesowa", e.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
