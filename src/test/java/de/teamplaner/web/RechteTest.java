package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Team;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class RechteTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;

    private Organisation organisation;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
    }

    private Testbrowser als(Rolle rolle) {
        return Testbrowser.angemeldet(port, daten.benutzer(rolle, organisation));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/benutzer", "/benutzer/neu", "/organisationen", "/organisationen/neu", "/audit", "/admin/backup"})
    void adminbereich_istFuerAndereRollenGesperrt(String seite) {
        assertThat(als(Rolle.LESER).hole(seite).status()).isEqualTo(403);
        assertThat(als(Rolle.MANAGER).hole(seite).status()).isEqualTo(403);
    }

    @Test
    void sicherung_enthaeltPasswortHashes_undIstNurFuerAdmins() {
        assertThat(als(Rolle.MANAGER).sende("/admin/backup/create").status()).isEqualTo(403);
        assertThat(als(Rolle.MANAGER).ladeHoch("/admin/backup/restore", "x.sql", "SELECT 1;").status()).isEqualTo(403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/teams/neu", "/mitarbeiter/neu", "/projekte/neu", "/aufgaben/neu", "/todos/neu", "/tags/neu", "/teams/1/bearbeiten"})
    void leser_darfFormulareNichtOeffnen(String seite) {
        assertThat(als(Rolle.LESER).hole(seite).status()).isEqualTo(403);
    }

    @Test
    void leser_kannNichtsAendern() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });
        Testbrowser leser = als(Rolle.LESER);

        assertThat(leser.sende("/teams", "name", "x", "farbe", "#112233").status()).isEqualTo(403);
        assertThat(leser.sende("/aufgaben/" + aufgabe.getId() + "/loeschen").status()).isEqualTo(403);
        assertThat(leser.sende("/aufgaben/" + aufgabe.getId() + "/kommentar", "inhalt", "x").status()).isEqualTo(403);
        assertThat(aufgaben.existsById(aufgabe.getId())).isTrue();
    }

    @Test
    void leser_siehtKeineSchreibelemente() {
        Team team = daten.team(organisation);
        Projekt projekt = daten.projekt(organisation, p -> p.setTeam(team));
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setProjekt(projekt));
        daten.mitarbeiter(organisation, m -> m.setTeam(team));
        daten.todo(organisation, t -> { });
        daten.tag(organisation);
        daten.notiz(team);
        Testbrowser leser = als(Rolle.LESER);

        for (String seite : List.of("/teams", "/projekte", "/aufgaben", "/aufgaben/board", "/mitarbeiter", "/todos", "/tags",
                "/teams/" + team.getId(), "/projekte/" + projekt.getId(), "/aufgaben/" + aufgabe.getId())) {
            String inhalt = leser.hole(seite).text().replaceAll("(?s)^.*?<main|<script.*?</script>|<form[^>]*action=\"/logout\"", "");
            assertThat(inhalt).as(seite).doesNotContain("/neu\"").doesNotContain("/bearbeiten\"")
                    .doesNotContain("onclick=\"loeschenBestaetigen").doesNotContain("/loeschen\"");
        }
    }

    @Test
    void leser_darfEigenesDashboardAnpassenUndZuruecksetzen() {
        Testbrowser leser = als(Rolle.LESER);

        assertThat(leser.sende("/dashboard/layout", "layoutJson", "[{\"id\":\"todos\",\"x\":0,\"y\":0,\"w\":4,\"h\":4}]").status()).isEqualTo(302);
        assertThat(leser.hole("/").text()).contains("\\\"id\\\":\\\"todos\\\"");
        assertThat(leser.sende("/dashboard/layout/reset").status()).isEqualTo(302);
        assertThat(leser.hole("/").text()).doesNotContain("\\\"id\\\":\\\"todos\\\"");
    }

    @Test
    void ohneAnmeldung_nurLoginseiteUndGestaltung() {
        Testbrowser fremd = new Testbrowser(port);

        assertThat(fremd.hole("/aufgaben").ziel()).endsWith("/login");
        assertThat(fremd.hole("/gibtsnicht").ziel()).endsWith("/login");
        assertThat(fremd.hole("/login").status()).isEqualTo(200);
        assertThat(fremd.hole("/css/custom.css").status()).isEqualTo(200);
    }

    @Test
    void falschesPasswort_wirdAbgelehnt() {
        Testbrowser browser = new Testbrowser(port);

        assertThat(browser.anmelden(daten.benutzer(Rolle.LESER, organisation).getBenutzername(), "falsch").ziel()).isEqualTo("/login?error");
        assertThat(browser.hole("/login?error").text()).contains("Benutzername oder Passwort falsch");
    }

    @Test
    void ungueltigesCsrfToken_wirdAbgelehnt() {
        Testbrowser manager = als(Rolle.MANAGER);
        manager.vergissCsrfToken();

        assertThat(manager.sende("/teams", "name", "x", "farbe", "#112233").status()).isEqualTo(403);
    }

    @Test
    void abmelden_beendetDieSitzung() {
        Testbrowser leser = als(Rolle.LESER);

        assertThat(leser.sende("/logout").ziel()).contains("/login");
        assertThat(leser.hole("/aufgaben").ziel()).endsWith("/login");
    }
}
