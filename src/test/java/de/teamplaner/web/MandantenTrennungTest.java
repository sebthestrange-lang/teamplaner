package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.repository.NotizRepository;
import de.teamplaner.repository.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Keine Organisation darf Daten einer anderen sehen oder ändern – auch nicht mit selbst gebauten Formularen. */
@Integrationstest
class MandantenTrennungTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private TeamRepository teams;
    @Autowired private NotizRepository notizen;

    private Organisation eigene;
    private Team fremdesTeam;
    private Mitarbeiter fremderMitarbeiter;
    private Projekt fremdesProjekt;
    private Aufgabe fremdeAufgabe;
    private Todo fremdesTodo;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        Organisation fremde = daten.organisation();
        fremdesTeam = daten.team(fremde);
        fremderMitarbeiter = daten.mitarbeiter(fremde, m -> { });
        fremdesProjekt = daten.projekt(fremde, p -> p.setFaelligAm(LocalDate.now()));
        fremdeAufgabe = daten.aufgabe(fremde, a -> a.setFaelligAm(LocalDate.now()));
        fremdesTodo = daten.todo(fremde, t -> t.setFaelligAm(LocalDate.now()));
        eigene = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, eigene));
    }

    @Test
    void seitenFremderEintraege_werdenNichtGefunden() {
        for (String seite : List.of("/teams/" + fremdesTeam.getId(), "/mitarbeiter/" + fremderMitarbeiter.getId(),
                "/projekte/" + fremdesProjekt.getId(), "/aufgaben/" + fremdeAufgabe.getId(),
                "/aufgaben/" + fremdeAufgabe.getId() + "/bearbeiten", "/todos/" + fremdesTodo.getId() + "/bearbeiten")) {
            assertThat(browser.hole(seite).status()).as(seite).isEqualTo(404);
        }
    }

    @Test
    void listenSucheKalenderUndExporte_zeigenNurEigeneEintraege() {
        for (String seite : List.of("/", "/mein-tag", "/teams", "/mitarbeiter", "/projekte", "/aufgaben", "/aufgaben/board", "/zeitplan", "/todos", "/kalender",
                "/suche?q=-", "/suche/schnell?q=-", "/aufgaben/export", "/projekte/export", "/mitarbeiter/export", "/todos/export")) {
            assertThat(browser.hole(seite).text()).as(seite)
                    .doesNotContain(fremdesTeam.getName()).doesNotContain(fremderMitarbeiter.getNachname())
                    .doesNotContain(fremdesProjekt.getName()).doesNotContain(fremdeAufgabe.getTitel()).doesNotContain(fremdesTodo.getTitel());
        }
    }

    @Test
    void dashboard_zaehltFremdeFaelligeTodosNichtMit() {
        assertThat(browser.hole("/").text().replaceAll("\\s+", " ")).containsPattern("Heute fällig</span> <span[^>]*>0<");

        daten.todo(eigene, t -> t.setFaelligAm(LocalDate.now()));

        assertThat(browser.hole("/").text().replaceAll("\\s+", " ")).containsPattern("Heute fällig</span> <span[^>]*>1<");
    }

    @Test
    void aufgabe_mitFremdemProjektUndMitarbeiter_wirdAbgelehntOhneNamenZuVerraten() {
        var antwort = browser.sende("/aufgaben", "titel", "Neu", "prioritaet", "MITTEL", "status", "OFFEN",
                "projekt", fremdesProjekt.getId().toString(), "mitarbeiter", fremderMitarbeiter.getId().toString());

        assertThat(antwort.status()).isEqualTo(200);
        assertThat(antwort.text()).contains("Dieses Projekt gibt es nicht mehr", "Diesen Mitarbeiter gibt es nicht mehr")
                .doesNotContain(fremdesProjekt.getName()).doesNotContain(fremderMitarbeiter.getNachname());
    }

    @Test
    void aufgabe_mitFremdemTag_bekommtIhnNicht() {
        Tag fremderTag = daten.tag(fremdesTeam.getOrganisation());

        browser.sende("/aufgaben", "titel", "Ohne Tag", "prioritaet", "MITTEL", "status", "OFFEN", "tagIds", fremderTag.getId().toString());

        assertThat(browser.hole("/aufgaben").text()).contains("Ohne Tag").doesNotContain(fremderTag.getName());
    }

    @Test
    void aufgabe_mitIdUndOrganisationImFormular_ueberschreibtNichts() {
        browser.sende("/aufgaben", "id", fremdeAufgabe.getId().toString(), "organisation.id", eigene.getId().toString(),
                "titel", "Gekapert", "prioritaet", "HOCH", "status", "OFFEN");

        assertThat(aufgaben.findByIdAndOrganisationId(fremdeAufgabe.getId(), fremdeAufgabe.getOrganisation().getId()))
                .get().extracting(Aufgabe::getTitel).isEqualTo(fremdeAufgabe.getTitel());
    }

    @Test
    void team_alsParameterUntergeschoben_wirdNichtUeberschrieben() {
        assertThat(browser.sende("/teams", "team", fremdesTeam.getId().toString(), "name", "Gekapert", "farbe", "#000000").status())
                .isEqualTo(400);

        assertThat(teams.findById(fremdesTeam.getId()).orElseThrow().getName()).isEqualTo(fremdesTeam.getName());
    }

    @Test
    void notiz_einerAnderenOrganisation_kannNichtGeloeschtWerden() {
        Notiz fremdeNotiz = daten.notiz(fremdesTeam);
        Team eigenesTeam = daten.team(eigene);

        assertThat(browser.sende("/teams/" + eigenesTeam.getId() + "/notizen/" + fremdeNotiz.getId() + "/loeschen").status()).isEqualTo(404);
        assertThat(notizen.existsById(fremdeNotiz.getId())).isTrue();
    }

    @Test
    void aktionenAufFremdeEintraege_werdenNichtGefunden() {
        for (String aktion : List.of("/aufgaben/" + fremdeAufgabe.getId() + "/loeschen", "/todos/" + fremdesTodo.getId() + "/erledigt",
                "/aufgaben/" + fremdeAufgabe.getId() + "/termin",
                "/aufgaben/" + fremdeAufgabe.getId() + "/checkliste/1", "/aufgaben/" + fremdeAufgabe.getId() + "/checkliste/1/loeschen",
                "/projekte/" + fremdesProjekt.getId() + "/loeschen", "/teams/" + fremdesTeam.getId() + "/loeschen",
                "/mitarbeiter/" + fremderMitarbeiter.getId() + "/loeschen")) {
            assertThat(browser.sende(aktion).status()).as(aktion).isEqualTo(404);
        }
        assertThat(browser.sende("/aufgaben/" + fremdeAufgabe.getId() + "/checkliste", "punkte", "Untergeschoben").status()).isEqualTo(404);
        assertThat(aufgaben.existsById(fremdeAufgabe.getId())).isTrue();
    }
}
