package de.teamplaner.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;

/** Führt nach einer Aktion zur vorherigen Seite zurück, damit gesetzte Filter erhalten bleiben. */
final class Ruecksprung {

    private Ruecksprung() {}

    /** Folgt dem Referer nur innerhalb dieser Anwendung, sonst geht es zum Standardziel. */
    static String zurVorherigenSeite(HttpServletRequest request, String standardziel) {
        return "redirect:" + Optional.ofNullable(request.getHeader(HttpHeaders.REFERER))
                .flatMap(referer -> eigeneAdresse(referer, request.getServerName()))
                .orElse(standardziel);
    }

    private static Optional<String> eigeneAdresse(String referer, String servername) {
        try {
            URI adresse = new URI(referer);
            String pfad = adresse.getRawPath();
            boolean eigene = servername.equalsIgnoreCase(adresse.getHost())
                    && pfad.startsWith("/") && !pfad.startsWith("//");
            if (!eigene) return Optional.empty();
            return Optional.of(adresse.getRawQuery() == null ? pfad : pfad + "?" + adresse.getRawQuery());
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }
}
