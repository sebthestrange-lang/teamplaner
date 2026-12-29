package de.teamplaner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AnmeldeschutzTest {

    private final Clock uhr = mock(Clock.class);
    private final Anmeldeschutz schutz = new Anmeldeschutz(uhr);
    private Instant jetzt = Instant.parse("2026-12-29T08:00:00Z");

    @BeforeEach
    void vorbereiten() {
        when(uhr.instant()).thenAnswer(aufruf -> jetzt);
        anfrageVon("10.0.0.1");
    }

    @AfterEach
    void aufraeumen() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void anfrageVon(String adresse) {
        MockHttpServletRequest anfrage = new MockHttpServletRequest();
        anfrage.setRemoteAddr(adresse);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(anfrage));
    }

    private void fehlversuche(int anzahl) {
        var anmeldung = UsernamePasswordAuthenticationToken.unauthenticated("mia", "falsch");
        for (int i = 0; i < anzahl; i++) {
            schutz.fehlgeschlagen(new AuthenticationFailureBadCredentialsEvent(anmeldung, new BadCredentialsException("falsch")));
        }
    }

    @Test
    void sperrtErstNachDemLetztenErlaubtenVersuch_undNurDiesesKontoVonHier() {
        fehlversuche(Anmeldeschutz.ERLAUBTE_FEHLVERSUCHE - 1);
        assertThat(schutz.istGesperrt("mia")).isFalse();

        fehlversuche(1);

        assertThat(schutz.istGesperrt("mia")).isTrue();
        assertThat(schutz.istGesperrt("ben")).isFalse();
        anfrageVon("10.0.0.2");
        assertThat(schutz.istGesperrt("mia")).isFalse();
    }

    @Test
    void sperreLaeuftAb_undDanachZaehltEsVonVorn() {
        fehlversuche(Anmeldeschutz.ERLAUBTE_FEHLVERSUCHE);

        jetzt = jetzt.plus(Anmeldeschutz.SPERRZEIT).plus(Duration.ofSeconds(1));
        assertThat(schutz.istGesperrt("mia")).isFalse();

        fehlversuche(1);
        assertThat(schutz.istGesperrt("mia")).isFalse();
    }

    @Test
    void gelungeneAnmeldung_loeschtDieFehlversuche() {
        fehlversuche(Anmeldeschutz.ERLAUBTE_FEHLVERSUCHE - 1);
        schutz.gelungen(new AuthenticationSuccessEvent(UsernamePasswordAuthenticationToken.authenticated("mia", null, null)));

        fehlversuche(1);

        assertThat(schutz.istGesperrt("mia")).isFalse();
    }
}
