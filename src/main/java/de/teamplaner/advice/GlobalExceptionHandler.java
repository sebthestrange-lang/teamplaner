package de.teamplaner.advice;

import de.teamplaner.exception.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(EntityNotFoundException.class)
    public ModelAndView handleEntityNotFound(EntityNotFoundException ex) {
        log.warn("Entity nicht gefunden: {}", ex.getMessage());
        return fehlerseite(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /** Fängt Konflikte ab, die erst die Datenbank bemerkt, z. B. zwei gleichzeitige Änderungen. */
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ModelAndView handleDatenkonflikt(DataAccessException ex) {
        log.warn("Datenkonflikt: {}", ex.getMostSpecificCause().getMessage());
        return fehlerseite(HttpStatus.CONFLICT, "Die Änderung steht im Konflikt mit vorhandenen Daten.");
    }

    /** Fehlende Rechte behandelt Spring Security (Login-Weiterleitung bzw. 403-Seite). */
    @ExceptionHandler(AccessDeniedException.class)
    public void handleZugriffVerweigert(AccessDeniedException ex) {
        throw ex;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleGenericException(Exception ex) {
        HttpStatusCode status = statusVon(ex);
        if (status.is4xxClientError()) {
            log.warn("Ungültige Anfrage ({}): {}", status.value(), ex.getMessage());
            return fehlerseite(status, null);
        }
        log.error("Unerwarteter Fehler", ex);
        return fehlerseite(status, null);
    }

    /** Falsche URLs, Parameter oder HTTP-Methoden sind Eingabefehler und keine Serverfehler. */
    private HttpStatusCode statusVon(Exception ex) {
        if (ex instanceof ErrorResponse antwort) return antwort.getStatusCode();
        if (ex instanceof TypeMismatchException || ex instanceof ConstraintViolationException) return HttpStatus.BAD_REQUEST;
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private ModelAndView fehlerseite(HttpStatusCode status, String meldung) {
        String view = status.value() == 404 ? "error/404" : status.is4xxClientError() ? "error/4xx" : "error/500";
        ModelAndView seite = new ModelAndView(view, status);
        seite.addObject("status", status.value());
        seite.addObject("fehler", meldung);
        return seite;
    }
}
