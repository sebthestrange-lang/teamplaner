package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Rolle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class SucheWebTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, organisation));
    }

    private String suche(String pfad, String text) {
        return browser.hole(pfad + "?q=" + URLEncoder.encode(text, StandardCharsets.UTF_8)).text();
    }

    @Test
    void suche_durchsuchtAlleBereiche() {
        Projekt projekt = daten.projekt(organisation, p -> p.setName("Quarz-Projekt"));
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setBeschreibung("betrifft Quarz"));
        daten.mitarbeiter(organisation, m -> m.setNachname("Quarzer"));
        daten.todo(organisation, t -> t.setTitel("Quarz & Co. kaufen"));

        String seite = suche("/suche", "quarz");

        assertThat(seite).contains("href=\"/projekte/" + projekt.getId() + "\"", "href=\"/aufgaben/" + aufgabe.getId() + "\"",
                "Mia Quarzer", "href=\"/todos?suche=Quarz%20%26%20Co.%20kaufen\"");
        assertThat(browser.hole("/todos?suche=Quarz%20%26%20Co.%20kaufen").text()).contains("Quarz &amp; Co. kaufen");
    }

    @Test
    void suche_mitMehrerenWoertern_findetVornameUndNachnameZusammen() {
        daten.mitarbeiter(organisation, m -> m.setNachname("Quarzer"));
        daten.mitarbeiter(organisation, m -> m.setNachname("Anders"));

        assertThat(suche("/suche", "quarzer mia")).contains("Mia Quarzer").doesNotContain("Mia Anders");
    }

    @Test
    void suche_nachPlatzhalterzeichen_findetNurDasZeichenSelbst() {
        daten.aufgabe(organisation, a -> a.setTitel("Rabatt 100% prüfen"));
        daten.aufgabe(organisation, a -> a.setTitel("Pfad C:\\temp und a_b"));

        assertThat(suche("/suche", "%")).contains("Rabatt 100%").doesNotContain("Pfad C:");
        assertThat(suche("/suche", "a_b")).contains("Pfad C:").doesNotContain("Rabatt");
        assertThat(suche("/suche", "c:\\")).contains("Pfad C:").doesNotContain("Rabatt");
    }

    @Test
    void schnellsuche_stelltOffenesVorErledigtesUndZeigtHoechstensFuenfJeBereich() {
        daten.aufgabe(organisation, a -> {
            a.setTitel("Aufbau A");
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        });
        for (String buchstabe : new String[]{"B", "C", "D", "E", "F"}) {
            daten.aufgabe(organisation, a -> a.setTitel("Aufbau " + buchstabe));
        }

        assertThat(suche("/suche/schnell", "aufbau")).containsSubsequence("Aufbau B", "Aufbau F").doesNotContain("Aufbau A");
        assertThat(suche("/suche", "aufbau")).containsSubsequence("Aufbau F", "Aufbau A");
    }

    @Test
    void schnellsuche_bietetAnlegenNurMitSchreibrecht() {
        assertThat(suche("/suche/schnell", "Angebot morgen !hoch")).contains("data-anlegen=\"/aufgaben/schnell\"", "data-anlegen=\"/todos/schnell\"", "Hoch");

        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.LESER, organisation));

        assertThat(suche("/suche/schnell", "Angebot")).doesNotContain("data-anlegen");
        assertThat(browser.hole("/profil").text()).contains("id=\"kommando\"").doesNotContain("Neue Aufgabe").doesNotContain("Audit-Log");
    }
}
