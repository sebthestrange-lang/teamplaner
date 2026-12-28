package de.teamplaner.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

/**
 * Beendet laufende Sitzungen. Rolle und Aktiv-Status werden nur beim Login gelesen –
 * ohne das Beenden würden Änderungen erst nach der nächsten Anmeldung wirken.
 */
@Service
@RequiredArgsConstructor
public class SitzungsService {

    private static final Logger log = LoggerFactory.getLogger(SitzungsService.class);

    private final SessionRegistry sessionRegistry;

    /** Meldet den Benutzer überall ab, außer in der Sitzung, aus der dieser Aufruf kommt. */
    public void beenden(String benutzername) {
        String eigeneSitzung = eigeneSitzungsId();
        List<SessionInformation> sitzungen = sessionRegistry.getAllPrincipals().stream()
                .filter(principal -> principal instanceof UserDetails benutzer
                        && benutzer.getUsername().equals(benutzername))
                .flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
                .filter(sitzung -> !sitzung.getSessionId().equals(eigeneSitzung))
                .toList();
        sitzungen.forEach(SessionInformation::expireNow);
        log.debug("{} Sitzung(en) von {} beendet", sitzungen.size(), benutzername);
    }

    private String eigeneSitzungsId() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
                ? request.getSessionId()
                : null;
    }
}
