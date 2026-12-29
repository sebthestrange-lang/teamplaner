package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class ChecklistenWebTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private JdbcTemplate jdbc;

    private Organisation organisation;
    private Mitarbeiter ich;
    private Aufgabe aufgabe;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        ich = daten.mitarbeiter(organisation, m -> { });
        aufgabe = daten.aufgabe(organisation, a -> {
            a.setMitarbeiter(ich);
            a.setFaelligAm(LocalDate.now());
        });
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, organisation));
    }

    private String adresse(Aufgabe aufgabe) {
        return "/aufgaben/" + aufgabe.getId() + "/checkliste";
    }

    private void aendern(String pfad, String... felder) {
        assertThat(browser.sende(adresse(aufgabe) + pfad, felder).status()).isEqualTo(204);
    }

    /** Punkte in ihrer Reihenfolge, erledigte mit einem Kreuz davor. */
    private List<String> punkte() {
        return jdbc.queryForList("SELECT CASE WHEN erledigt THEN 'x ' ELSE '' END || inhalt FROM checklistenpunkte WHERE aufgabe_id = ? ORDER BY position",
                String.class, aufgabe.getId());
    }

    private String punkt(String inhalt) {
        return "/" + jdbc.queryForObject("SELECT id FROM checklistenpunkte WHERE aufgabe_id = ? AND inhalt = ?", Long.class, aufgabe.getId(), inhalt);
    }

    private String detailseite(Testbrowser leser) {
        return leser.hole("/aufgaben/" + aufgabe.getId()).text();
    }

    @Test
    void anlegenAbhakenUmbenennenUndVerschieben_werdenGespeichert() {
        aendern("", "punkte", "Eins\nZwei\n[x] Drei");
        assertThat(punkte()).containsExactly("Eins", "Zwei", "x Drei");

        aendern(punkt("Eins"), "erledigt", "true");
        aendern(punkt("Eins"), "stelle", "2");
        aendern(punkt("Drei"), "erledigt", "false");
        aendern(punkt("Zwei"), "inhalt", "Zwei & <b>mehr</b>");

        assertThat(punkte()).containsExactly("Zwei & <b>mehr</b>", "Drei", "x Eins");
        assertThat(detailseite(browser)).contains("1 von 3", "Zwei &amp; &lt;b&gt;mehr&lt;/b&gt;</span>").doesNotContain("<b>mehr</b>");
    }

    @Test
    void geloeschterPunkt_kommtMitRueckgaengigAnSeineStelleZurueck() {
        aendern("", "punkte", "Eins\n[x] Zwei\nDrei");

        aendern(punkt("Zwei") + "/loeschen");
        assertThat(punkte()).containsExactly("Eins", "Drei");

        aendern("", "punkte", "[x] Zwei", "stelle", "1");
        assertThat(punkte()).containsExactly("Eins", "x Zwei", "Drei");
    }

    @Test
    void allesAbgehakt_schlaegtDenAbschlussVorSolangeDieAufgabeOffenIst() {
        assertThat(detailseite(browser)).contains("Checkliste").doesNotContain("check-fortschritt", "Aufgabe abschließen");
        aendern("", "punkte", "[x] Eins\nZwei");
        assertThat(detailseite(browser)).doesNotContain("Aufgabe abschließen");

        aendern(punkt("Zwei"), "erledigt", "true");
        assertThat(detailseite(browser)).contains("Aufgabe abschließen");

        browser.sende("/aufgaben/" + aufgabe.getId() + "/status", "status", "ABGESCHLOSSEN");
        assertThat(detailseite(browser)).contains("2 von 2").doesNotContain("Aufgabe abschließen");
    }

    @Test
    void listen_zeigenDenStandNurBeiAufgabenMitCheckliste() {
        browser.sende("/profil/mitarbeiter", "mitarbeiter", ich.getId().toString());
        List<String> seiten = List.of("/aufgaben", "/aufgaben/board", "/mein-tag", "/zeitplan");
        for (String seite : seiten) {
            assertThat(browser.hole(seite).text()).as(seite).contains(aufgabe.getTitel()).doesNotContain("Checkliste: ");
        }

        aendern("", "punkte", "[x] Eins\nZwei");

        for (String seite : seiten) {
            assertThat(browser.hole(seite).text()).as(seite).contains("Checkliste: 1 von 2 erledigt");
        }
    }

    @Test
    void leser_siehtDiePunkteOhneSchreibelemente() {
        Testbrowser leser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.LESER, organisation));
        assertThat(detailseite(leser)).doesNotContain("Checkliste");
        aendern("", "punkte", "[x] Eins\nZwei");

        assertThat(detailseite(leser)).contains("Checkliste", "1 von 2", ">Zwei</span>", "aria-label=\"Erledigt\"")
                .doesNotContain("contenteditable", "data-aendern", "check-griff", "name=\"punkte\"");
        assertThat(leser.sende(adresse(aufgabe), "punkte", "Drei").status()).isEqualTo(403);
        assertThat(leser.sende(adresse(aufgabe) + punkt("Zwei"), "erledigt", "true").status()).isEqualTo(403);
        assertThat(leser.sende(adresse(aufgabe) + punkt("Zwei") + "/loeschen").status()).isEqualTo(403);
        assertThat(punkte()).containsExactly("x Eins", "Zwei");
    }

    @Test
    void punktEinerAnderenAufgabe_wirdNichtGefunden() {
        aendern("", "punkte", "Eins");
        Aufgabe andere = daten.aufgabe(organisation, a -> { });

        assertThat(browser.sende(adresse(andere) + punkt("Eins"), "erledigt", "true").status()).isEqualTo(404);
        assertThat(browser.sende(adresse(andere) + punkt("Eins") + "/loeschen").status()).isEqualTo(404);
        assertThat(punkte()).containsExactly("Eins");
    }

    @Test
    void bearbeitenDerAufgabe_laesstDieChecklisteStehen() {
        aendern("", "punkte", "Eins\nZwei");

        browser.sende("/aufgaben/" + aufgabe.getId(), "titel", "Neuer Titel", "prioritaet", "HOCH", "status", "OFFEN");

        assertThat(aufgaben.findById(aufgabe.getId()).orElseThrow().getTitel()).isEqualTo("Neuer Titel");
        assertThat(punkte()).containsExactly("Eins", "Zwei");
    }

    @Test
    void loeschenDerAufgabe_nimmtDieChecklisteMit() {
        aendern("", "punkte", "Eins\nZwei");

        assertThat(browser.sende("/aufgaben/" + aufgabe.getId() + "/loeschen").status()).isEqualTo(302);

        assertThat(aufgaben.existsById(aufgabe.getId())).isFalse();
        assertThat(punkte()).isEmpty();
    }
}
