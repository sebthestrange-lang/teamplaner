package de.teamplaner.service;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bremst das Raten von Passwörtern: Nach zu vielen Fehlversuchen ist die Anmeldung kurz gesperrt.
 * Gezählt wird je Benutzername und Herkunft, damit niemand von außen fremde Konten aussperren kann.
 */
@Component
public class Anmeldeschutz {

    static final int ERLAUBTE_FEHLVERSUCHE = 10;
    static final Duration SPERRZEIT = Duration.ofMinutes(5);
    /** Obergrenze, damit erfundene Benutzernamen den Speicher nicht füllen; der älteste Eintrag weicht. */
    private static final int HOECHSTENS_EINTRAEGE = 10_000;

    private record Schluessel(String benutzername, String herkunft) {
    }

    private record Fehlversuche(int anzahl, Instant letzter) {
    }

    private final Clock uhr;
    private final Map<Schluessel, Fehlversuche> fehlversuche = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Schluessel, Fehlversuche> aeltester) {
            return size() > HOECHSTENS_EINTRAEGE;
        }
    };

    public Anmeldeschutz() {
        this(Clock.systemUTC());
    }

    Anmeldeschutz(Clock uhr) {
        this.uhr = uhr;
    }

    @EventListener
    public synchronized void fehlgeschlagen(AuthenticationFailureBadCredentialsEvent ereignis) {
        Schluessel schluessel = schluessel(ereignis.getAuthentication().getName());
        fehlversuche.put(schluessel, new Fehlversuche(anzahl(schluessel) + 1, uhr.instant()));
    }

    @EventListener
    public synchronized void gelungen(AuthenticationSuccessEvent ereignis) {
        fehlversuche.remove(schluessel(ereignis.getAuthentication().getName()));
    }

    public synchronized boolean istGesperrt(String benutzername) {
        return anzahl(schluessel(benutzername)) >= ERLAUBTE_FEHLVERSUCHE;
    }

    private int anzahl(Schluessel schluessel) {
        Fehlversuche bisher = fehlversuche.get(schluessel);
        return bisher == null || bisher.letzter().plus(SPERRZEIT).isBefore(uhr.instant()) ? 0 : bisher.anzahl();
    }

    private static Schluessel schluessel(String benutzername) {
        String herkunft = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes anfrage
                ? anfrage.getRequest().getRemoteAddr() : "";
        return new Schluessel(benutzername, herkunft);
    }
}
