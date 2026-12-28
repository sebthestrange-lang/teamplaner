package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.repository.OrganisationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Formulare für Projekte, Mitarbeiter, Teams, Tags und Organisationen. */
@Integrationstest
class StammdatenWebTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private OrganisationRepository organisationen;
    @Autowired private JdbcTemplate jdbc;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, organisation));
    }

    @Test
    void projektLoeschen_warntVorherUndEntferntSeineAufgaben() {
        Projekt projekt = daten.projekt(organisation, p -> { });
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setProjekt(projekt));

        assertThat(browser.hole("/projekte/" + projekt.getId()).text()).contains("Alle Aufgaben des Projekts werden mitgelöscht.");
        browser.sende("/projekte/" + projekt.getId() + "/loeschen");

        assertThat(aufgaben.existsById(aufgabe.getId())).isFalse();
    }

    @Test
    void projekt_bearbeiten_behaeltDieFaelligkeit() {
        String projekt = "/projekte/" + daten.projekt(organisation, p -> p.setFaelligAm(LocalDate.of(2027, 1, 7))).getId();
        assertThat(browser.hole(projekt + "/bearbeiten").text()).contains("value=\"2027-01-07\"");

        browser.sende(projekt, "name", "Umbenannt", "status", "AKTIV", "farbe", "#112233", "faelligAm", "2027-01-07");

        assertThat(browser.hole(projekt).text()).contains("Umbenannt", "07.01.2027");
    }

    @Test
    void projekt_pmLinkMitJavascript_wirdAbgelehnt() {
        assertThat(browser.sende("/projekte", "name", "Neu", "status", "AKTIV", "farbe", "#112233", "pmLink", "javascript:alert(1)").text())
                .contains("die mit http:// oder https:// beginnt");
    }

    @Test
    void projekt_pmLinkAusAltdaten_wirdNurAlsWebadresseVerlinkt() {
        Projekt projekt = daten.projekt(organisation, p -> p.setPmLink("https://example.org/pm"));
        String seite = "/projekte/" + projekt.getId();
        assertThat(browser.hole(seite).text()).contains("href=\"https://example.org/pm\"");

        jdbc.update("UPDATE projekte SET pm_link = 'javascript:alert(1)' WHERE id = ?", projekt.getId());

        assertThat(browser.hole(seite).text()).doesNotContain("javascript:alert(1)");
    }

    @Test
    void geloeschtesTeam_imFormularNochAusgewaehlt_nenntDenGrund() {
        assertThat(browser.sende("/mitarbeiter", "vorname", "Mia", "nachname", "Muster", "team", "999999").text())
                .contains("Dieses Team gibt es nicht mehr");
        assertThat(browser.sende("/projekte", "name", "Neu", "status", "AKTIV", "farbe", "#112233", "team", "999999").text())
                .contains("Dieses Team gibt es nicht mehr");
    }

    @Test
    void mitarbeiter_abgewaehlteBenachrichtigung_bleibtNachDemSpeichernAus() {
        String mitarbeiter = "/mitarbeiter/" + daten.mitarbeiter(organisation, m -> { }).getId();
        String angehakt = "name=\"benachrichtigungenAktiv\"[^>]*checked";
        assertThat(browser.hole(mitarbeiter + "/bearbeiten").text()).containsPattern(angehakt);

        browser.sende(mitarbeiter, "vorname", "Mia", "nachname", "Muster", "_benachrichtigungenAktiv", "on");

        assertThat(browser.hole(mitarbeiter + "/bearbeiten").text()).doesNotContainPattern(angehakt);
    }

    @Test
    void mitarbeiter_ausFalschemTeamEntfernen_nenntDenGrund() {
        Team richtig = daten.team(organisation);
        Team falsch = daten.team(organisation);
        Mitarbeiter mitarbeiter = daten.mitarbeiter(organisation, m -> m.setTeam(richtig));

        browser.sende("/teams/" + falsch.getId() + "/mitarbeiter/" + mitarbeiter.getId() + "/entfernen");

        assertThat(browser.hole("/teams/" + falsch.getId()).text()).contains("gehört nicht zum Team " + falsch.getName());
        assertThat(browser.hole("/teams/" + richtig.getId()).text()).contains(mitarbeiter.getNachname());
    }

    @Test
    void teamUndTag_neuesFormular_schlaegtDieStandardfarbeVor() {
        for (String formular : new String[]{"/teams/neu", "/tags/neu", "/projekte/neu"}) {
            assertThat(browser.hole(formular).text()).as(formular).contains("value=\"" + Farben.STANDARD + "\"");
        }
    }

    @Test
    void teamUndTag_ungueltigeFarbe_wirdAbgelehnt() {
        for (String ziel : new String[]{"/teams", "/tags"}) {
            assertThat(browser.sende(ziel, "name", "Neu", "farbe", "red;background:url(x)").text()).as(ziel).contains(Farben.MELDUNG);
        }
    }

    @Test
    void organisation_mitDaten_kannNichtGeloeschtWerden() {
        Testbrowser admin = Testbrowser.angemeldet(port, daten.benutzer(Rolle.ADMIN, organisation));
        Organisation leere = daten.organisation();

        admin.sende("/organisationen/" + organisation.getId() + "/loeschen");
        assertThat(admin.hole("/organisationen").text()).contains("kann nicht gelöscht werden");
        admin.sende("/organisationen/" + leere.getId() + "/loeschen");

        assertThat(organisationen.existsById(organisation.getId())).isTrue();
        assertThat(organisationen.existsById(leere.getId())).isFalse();
    }
}
