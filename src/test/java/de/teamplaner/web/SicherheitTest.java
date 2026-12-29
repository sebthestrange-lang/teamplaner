package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.enums.Rolle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Anmeldeschutz, Sicherheits-Kopfzeilen und Eingaben, die keinen Serverfehler auslösen dürfen. */
@Integrationstest
class SicherheitTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;

    private Organisation organisation;
    private Benutzer benutzer;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        benutzer = daten.benutzer(Rolle.MANAGER, organisation);
    }

    @Test
    void passwortRaten_sperrtDieAnmeldung_auchFuerErfundeneNamen() {
        for (String name : List.of(benutzer.getBenutzername(), Testdaten.name("erfunden"))) {
            Testbrowser browser = new Testbrowser(port);
            for (int i = 1; i < 10; i++) {
                assertThat(browser.anmelden(name, "falsch").ziel()).isEqualTo("/login?error");
            }
            assertThat(browser.anmelden(name, "falsch").ziel()).isEqualTo("/login?gesperrt");
            assertThat(browser.anmelden(name, Testdaten.PASSWORT).ziel()).isEqualTo("/login?gesperrt");
        }
        assertThat(new Testbrowser(port).hole("/login?gesperrt").text()).contains("Zu viele Fehlversuche");
        assertThat(new Testbrowser(port).anmelden(daten.benutzer(Rolle.LESER, organisation).getBenutzername(), Testdaten.PASSWORT).ziel()).isEqualTo("/");
    }

    @Test
    void antworten_tragenSicherheitsKopfzeilen() {
        var kopf = new Testbrowser(port).hole("/login").kopf();

        assertThat(kopf.firstValue("Content-Security-Policy").orElse("")).contains("default-src 'self'", "frame-ancestors 'none'", "form-action 'self'");
        assertThat(kopf.firstValue("Referrer-Policy")).contains("same-origin");
        assertThat(kopf.firstValue("Set-Cookie").orElse("")).contains("HttpOnly", "SameSite=Lax");
    }

    @Test
    void dateienVomCdn_sindMitPruefsummeEingebunden() {
        Testbrowser browser = Testbrowser.angemeldet(port, benutzer);
        for (String seite : List.of("/", "/login", "/aufgaben/board")) {
            assertThat(browser.hole(seite).text()).as(seite).contains("https://cdn.jsdelivr.net/")
                    .doesNotContainPattern("https://cdn\\.jsdelivr\\.net/[^\"]*\"(?! integrity=\"sha384-)");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"999999999-12", "%2B999999999-12", "-999999999-01", "0000-01", "10000-01"})
    void kalender_ausserhalbSinnvollerJahre_istEineFalscheAnfrage(String monat) {
        assertThat(Testbrowser.angemeldet(port, benutzer).hole("/kalender?monat=" + monat).status()).isEqualTo(400);
    }

    @Test
    void sehrLangeSchnelleingabe_wirdBeantwortet() {
        Testbrowser browser = Testbrowser.angemeldet(port, benutzer);
        String text = "bis+".repeat(1800) + "x";
        for (String adresse : List.of("/aufgaben/schnell/vorschau?titel=", "/todos/schnell/vorschau?titel=", "/suche/schnell?q=")) {
            assertThat(browser.hole(adresse + text).status()).as(adresse).isEqualTo(200);
        }
    }

    @Test
    void schnelleingabe_mitUnmoeglichemZeitraum_istEineFalscheAnfrage() {
        assertThat(Testbrowser.angemeldet(port, benutzer).sende("/aufgaben/schnell", "titel", "Unmöglich",
                "beginnAm", "2099-02-02", "faelligAm", "2099-01-01").status()).isEqualTo(400);
    }

    @Test
    void gleichzeitigesLoeschen_istKeinServerfehler() {
        Testbrowser browser = Testbrowser.angemeldet(port, benutzer);
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });
        browser.sende("/aufgaben/" + aufgabe.getId() + "/checkliste", "punkte", "Eins\nZwei\nDrei");

        List<Integer> antworten = Stream.generate(() -> CompletableFuture.supplyAsync(
                        () -> browser.sende("/aufgaben/" + aufgabe.getId() + "/loeschen").status()))
                .limit(6).toList().stream().map(CompletableFuture::join).toList();

        assertThat(antworten).contains(302).allMatch(status -> List.of(302, 404, 409).contains(status));
    }
}
