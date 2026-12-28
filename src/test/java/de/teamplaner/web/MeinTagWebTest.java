package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.repository.BenutzerRepository;
import de.teamplaner.repository.TodoRepository;
import de.teamplaner.web.Testbrowser.Antwort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Integrationstest
class MeinTagWebTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private TodoRepository todos;
    @Autowired private BenutzerRepository benutzerRepository;

    private Organisation organisation;
    private Mitarbeiter ich;
    private Benutzer benutzer;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        ich = daten.mitarbeiter(organisation, m -> { });
        benutzer = daten.benutzer(Rolle.MANAGER, organisation);
        browser = Testbrowser.angemeldet(port, benutzer);
    }

    private void verknuepfen() {
        browser.sende("/profil/mitarbeiter", "mitarbeiter", ich.getId().toString());
    }

    private Aufgabe meineAufgabe(LocalDate faelligAm) {
        return daten.aufgabe(organisation, a -> {
            a.setMitarbeiter(ich);
            a.setFaelligAm(faelligAm);
        });
    }

    private Antwort imHintergrund(String pfad, String... felder) {
        return browser.sendeMitKopf("X-Requested-With", "XMLHttpRequest", pfad, felder);
    }

    private Aufgabe geladen(Aufgabe aufgabe) {
        return aufgaben.findById(aufgabe.getId()).orElseThrow();
    }

    /** Der Verweis im Konto ist ein Proxy; seine ID lässt sich auch ohne Sitzung lesen. */
    private Long verknuepfterMitarbeiter() {
        Mitarbeiter mitarbeiter = benutzerRepository.findById(benutzer.getId()).orElseThrow().getMitarbeiter();
        return mitarbeiter == null ? null : mitarbeiter.getId();
    }

    @Test
    void ohneVerknuepfung_fragtDieSeiteUndSchlaegtDenGleichnamigenVor() {
        benutzer.setAnzeigename(ich.getVollstaendigerName().toUpperCase());
        benutzerRepository.save(benutzer);
        Mitarbeiter anderer = daten.mitarbeiter(organisation, m -> { });

        String seite = browser.hole("/mein-tag").text();

        assertThat(seite).contains("Wer bist du?")
                .contains("<option value=\"" + ich.getId() + "\" selected=\"selected\">")
                .contains("<option value=\"" + anderer.getId() + "\">");
    }

    @Test
    void verknuepfen_fuehrtZurueckUndZeigtNurEigeneAufgaben() {
        Aufgabe meine = meineAufgabe(HEUTE);
        Aufgabe andere = daten.aufgabe(organisation, a -> a.setFaelligAm(HEUTE));

        Antwort antwort = browser.sendeMitKopf("Referer", browser.basis() + "/mein-tag",
                "/profil/mitarbeiter", "mitarbeiter", ich.getId().toString());

        assertThat(antwort.ziel()).isEqualTo("/mein-tag");
        assertThat(browser.hole("/mein-tag").text())
                .contains("Dein Konto gehört jetzt zu " + ich.getVollstaendigerName(), ", Mia</h1>", "noch eine Aufgabe für heute", meine.getTitel())
                .doesNotContain(andere.getTitel());
    }

    @Test
    void verknuepfung_laesstSichImProfilAufheben() {
        verknuepfen();
        assertThat(verknuepfterMitarbeiter()).isEqualTo(ich.getId());
        assertThat(browser.hole("/profil").text()).contains("<option value=\"" + ich.getId() + "\" selected=\"selected\">");

        assertThat(browser.sende("/profil/mitarbeiter", "mitarbeiter", "").ziel()).isEqualTo("/profil");

        assertThat(verknuepfterMitarbeiter()).isNull();
    }

    @Test
    void verknuepfen_mitMitarbeiterEinerAnderenOrganisation_wirdAbgelehnt() {
        Mitarbeiter fremder = daten.mitarbeiter(daten.organisation(), m -> { });

        assertThat(browser.sende("/profil/mitarbeiter", "mitarbeiter", fremder.getId().toString()).status()).isEqualTo(400);

        assertThat(verknuepfterMitarbeiter()).isNull();
        assertThat(browser.hole("/mein-tag").text()).doesNotContain(fremder.getNachname());
    }

    @Test
    void verknuepfterMitarbeiter_gehtVerlorenWennErGeloeschtWird() {
        verknuepfen();

        assertThat(browser.sende("/mitarbeiter/" + ich.getId() + "/loeschen").status()).isEqualTo(302);

        assertThat(verknuepfterMitarbeiter()).isNull();
        assertThat(browser.hole("/mein-tag").text()).contains("Es gibt noch keine Mitarbeiter");
    }

    @Test
    void abhaengigkeiten_nennenWerAufWenWartet() {
        verknuepfen();
        Mitarbeiter bernd = daten.mitarbeiter(organisation, m -> m.setVorname("Bernd"));
        Aufgabe meine = meineAufgabe(HEUTE);
        Aufgabe seine = daten.aufgabe(organisation, a -> {
            a.setMitarbeiter(bernd);
            a.setBlockiertVon(Set.of(meine));
        });

        assertThat(browser.hole("/mein-tag").text().replaceAll("\\s+", " "))
                .contains(bernd.getVollstaendigerName() + " wartet darauf für</span> <a href=\"/aufgaben/" + seine.getId());
    }

    @Test
    void abhaken_imHintergrund_verschiebtDieAufgabeNachHeuteErledigt() {
        verknuepfen();
        Aufgabe meine = meineAufgabe(HEUTE.minusDays(1));
        assertThat(browser.hole("/mein-tag").text()).contains("Überfällig");

        assertThat(imHintergrund("/aufgaben/" + meine.getId() + "/status", "status", "ABGESCHLOSSEN").status()).isEqualTo(204);

        assertThat(browser.hole("/mein-tag").text()).contains("Heute erledigt", "für heute ist alles erledigt", meine.getTitel())
                .doesNotContain("Überfällig</span>");
    }

    @Test
    void verschieben_setztUndEntferntDieFaelligkeit() {
        Aufgabe meine = meineAufgabe(HEUTE);
        String pfad = "/aufgaben/" + meine.getId() + "/termin";

        assertThat(imHintergrund(pfad, "faelligAm", "2099-03-01").status()).isEqualTo(204);
        assertThat(geladen(meine).getFaelligAm()).isEqualTo("2099-03-01");

        assertThat(imHintergrund(pfad, "faelligAm", "").status()).isEqualTo(204);
        assertThat(geladen(meine).getFaelligAm()).isNull();

        assertThat(imHintergrund(pfad, "faelligAm", "morgen").status()).isEqualTo(400);
    }

    @Test
    void todos_dieFaelligSind_lassenSichAbhaken() {
        verknuepfen();
        Todo faellig = daten.todo(organisation, t -> t.setFaelligAm(HEUTE));
        Todo spaeter = daten.todo(organisation, t -> t.setFaelligAm(HEUTE.plusDays(1)));
        Todo ohneDatum = daten.todo(organisation, t -> { });
        assertThat(browser.hole("/mein-tag").text()).contains(faellig.getTitel())
                .doesNotContain(spaeter.getTitel()).doesNotContain(ohneDatum.getTitel());

        assertThat(imHintergrund("/todos/" + faellig.getId() + "/erledigt").status()).isEqualTo(204);

        assertThat(todos.findById(faellig.getId()).orElseThrow().isErledigt()).isTrue();
        assertThat(browser.hole("/mein-tag").text()).doesNotContain(faellig.getTitel());
    }

    @Test
    void schnelleingabe_gehoertOhneAngabenMirUndGiltHeute() {
        verknuepfen();
        assertThat(browser.hole("/mein-tag").text())
                .contains("name=\"mitarbeiter\" value=\"" + ich.getId() + "\"", "name=\"faelligAm\" value=\"" + HEUTE + "\"");

        browser.sende("/aufgaben/schnell", "titel", "Rückruf", "mitarbeiter", ich.getId().toString(), "faelligAm", HEUTE.toString());
        browser.sende("/aufgaben/schnell", "titel", "Folien übermorgen @ich");

        assertThat(aufgaben.findByMitarbeiter(ich)).extracting(Aufgabe::getTitel, Aufgabe::getFaelligAm).containsExactlyInAnyOrder(
                tuple("Rückruf", HEUTE), tuple("Folien", HEUTE.plusDays(2)));
    }

    @Test
    void menue_zaehltWasHeuteDranIst() {
        meineAufgabe(HEUTE);
        meineAufgabe(HEUTE.minusDays(5));
        meineAufgabe(HEUTE.plusDays(1));
        daten.aufgabe(organisation, a -> {
            a.setMitarbeiter(ich);
            a.setFaelligAm(HEUTE);
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        });
        String zaehler = "Mein Tag</span>\\s*<span class=\"badge badge-primary-soft\">";
        assertThat(browser.hole("/teams").text()).doesNotContainPattern(zaehler);

        verknuepfen();

        assertThat(browser.hole("/teams").text()).containsPattern(zaehler + "2</span>");
    }

    @Test
    void leser_siehtSeinenTagAberKeineSchreibelemente() {
        Aufgabe meine = meineAufgabe(HEUTE);
        Todo todo = daten.todo(organisation, t -> t.setFaelligAm(HEUTE));
        Testbrowser leser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.LESER, organisation));
        assertThat(leser.sende("/profil/mitarbeiter", "mitarbeiter", ich.getId().toString()).status()).isEqualTo(302);

        assertThat(leser.hole("/mein-tag").text()).contains(meine.getTitel(), todo.getTitel())
                .doesNotContain("data-aendern", "/aufgaben/schnell", "data-bs-toggle=\"dropdown\"");
        assertThat(leser.sende("/aufgaben/" + meine.getId() + "/termin", "faelligAm", "2099-01-01").status()).isEqualTo(403);
        assertThat(geladen(meine).getFaelligAm()).isEqualTo(HEUTE);
    }
}
