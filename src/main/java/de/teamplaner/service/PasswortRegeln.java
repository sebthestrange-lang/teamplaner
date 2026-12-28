package de.teamplaner.service;

import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Anforderungen an neue Passwörter – einheitlich für Benutzerverwaltung und eigenes Profil. */
public final class PasswortRegeln {

    private static final int MIN_ZEICHEN = 8;
    /** Mehr verarbeitet BCrypt nicht; längere Eingaben lehnt der PasswordEncoder ab. */
    private static final int MAX_BYTES = 72;

    private PasswortRegeln() {}

    /** Liefert die Meldung zur ersten verletzten Regel oder ein leeres Optional. */
    public static Optional<String> verstoss(String passwort, String bestaetigung) {
        if (!StringUtils.hasText(passwort)) {
            return Optional.of("Bitte ein Passwort eingeben.");
        }
        if (passwort.length() < MIN_ZEICHEN) {
            return Optional.of("Das Passwort muss mindestens " + MIN_ZEICHEN + " Zeichen haben.");
        }
        if (passwort.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.of("Das Passwort ist zu lang: höchstens " + MAX_BYTES + " Zeichen, Umlaute zählen doppelt.");
        }
        if (!passwort.equals(bestaetigung)) {
            return Optional.of("Die Passwörter stimmen nicht überein.");
        }
        return Optional.empty();
    }
}
