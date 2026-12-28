package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.model.enums.TodoWiederholung;
import de.teamplaner.web.Testbrowser.Antwort;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Jede Seite muss für jede Rolle vollständig erscheinen – ein Fehler im Template bricht sie mitten im HTML ab. */
@Integrationstest
class SeitenTest {

    private static final List<String> LISTEN = List.of("/", "/mein-tag", "/kalender", "/kalender?monat=2027-02", "/teams", "/mitarbeiter",
            "/projekte", "/aufgaben", "/aufgaben/board", "/zeitplan", "/todos", "/tags", "/suche", "/suche?q=e", "/profil");

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;

    private Organisation organisation;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
    }

    private void pruefeSeiten(Rolle rolle, List<String> seiten) {
        pruefeSeiten(Testbrowser.angemeldet(port, daten.benutzer(rolle, organisation)), seiten);
    }

    private void pruefeSeiten(Testbrowser browser, List<String> seiten) {
        SoftAssertions.assertSoftly(weich -> seiten.forEach(seite -> {
            Antwort antwort = browser.hole(seite);
            weich.assertThat(antwort.status()).as(seite).isEqualTo(200);
            weich.assertThat(antwort.text().strip()).as(seite).startsWith("<!DOCTYPE html>").endsWith("</html>");
        }));
    }

    @ParameterizedTest
    @EnumSource(Rolle.class)
    void listenUndDetails_mitDaten_erscheinenVollstaendig(Rolle rolle) {
        Team team = daten.team(organisation);
        Mitarbeiter mitarbeiter = daten.mitarbeiter(organisation, m -> {
            m.setTeam(team);
            m.setEmail("mia@example.org");
        });
        Projekt projekt = daten.projekt(organisation, p -> {
            p.setTeam(team);
            p.setPmLink("https://example.org/projekt");
            p.setFaelligAm(LocalDate.now());
        });
        Aufgabe blocker = daten.aufgabe(organisation, a -> a.setStatus(AufgabenStatus.ABGESCHLOSSEN));
        Tag tag = daten.tag(organisation);
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> {
            a.setProjekt(projekt);
            a.setMitarbeiter(mitarbeiter);
            a.setFaelligAm(LocalDate.now().minusDays(1));
            a.setTags(Set.of(tag));
            a.setBlockiertVon(Set.of(blocker));
        });
        daten.kommentar(aufgabe, daten.benutzer(Rolle.LESER, organisation));
        daten.notiz(team);
        daten.todo(organisation, t -> t.setFaelligAm(LocalDate.now()));
        daten.todo(organisation, t -> t.setWiederholung(TodoWiederholung.TAEGLICH));

        Testbrowser browser = Testbrowser.angemeldet(port, daten.benutzer(rolle, organisation));
        browser.sende("/profil/mitarbeiter", "mitarbeiter", mitarbeiter.getId().toString());
        pruefeSeiten(browser, LISTEN);
        pruefeSeiten(browser, List.of("/teams/" + team.getId(), "/mitarbeiter/" + mitarbeiter.getId(),
                "/projekte/" + projekt.getId(), "/aufgaben/" + aufgabe.getId(), "/aufgaben/" + blocker.getId()));
    }

    @Test
    void listen_ohneDaten_erscheinenVollstaendig() {
        pruefeSeiten(Rolle.MANAGER, LISTEN);
    }

    @Test
    void formulare_zumAnlegenUndBearbeiten_erscheinenVollstaendig() {
        Tag tag = daten.tag(organisation);
        pruefeSeiten(Rolle.MANAGER, List.of("/teams/neu", "/mitarbeiter/neu", "/projekte/neu", "/aufgaben/neu", "/todos/neu", "/tags/neu",
                "/teams/" + daten.team(organisation).getId() + "/bearbeiten",
                "/mitarbeiter/" + daten.mitarbeiter(organisation, m -> { }).getId() + "/bearbeiten",
                "/projekte/" + daten.projekt(organisation, p -> { }).getId() + "/bearbeiten",
                "/aufgaben/" + daten.aufgabe(organisation, a -> a.setTags(Set.of(tag))).getId() + "/bearbeiten",
                "/todos/" + daten.todo(organisation, t -> { }).getId() + "/bearbeiten",
                "/tags/" + tag.getId() + "/bearbeiten"));
    }

    @Test
    void adminseiten_erscheinenVollstaendig() {
        long benutzerId = daten.benutzer(Rolle.LESER, organisation).getId();
        pruefeSeiten(Rolle.ADMIN, List.of("/organisationen", "/organisationen/neu", "/organisationen/" + organisation.getId() + "/bearbeiten",
                "/benutzer", "/benutzer/neu", "/benutzer/" + benutzerId + "/bearbeiten", "/benutzer/" + benutzerId + "/passwort",
                "/audit", "/admin/backup"));
    }
}
