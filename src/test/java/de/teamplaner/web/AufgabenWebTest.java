package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.web.Testbrowser.Antwort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class AufgabenWebTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, organisation));
    }

    private Aufgabe aktuell(Aufgabe aufgabe) {
        return aufgaben.findById(aufgabe.getId()).orElseThrow();
    }

    @Test
    void bearbeiten_datumsfeldImIsoFormat_speichernBehaeltDieFaelligkeit() {
        LocalDate termin = LocalDate.of(2027, 1, 7);
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setFaelligAm(termin));

        assertThat(browser.hole("/aufgaben/" + aufgabe.getId() + "/bearbeiten").text()).contains("value=\"2027-01-07\"");
        Antwort antwort = browser.sende("/aufgaben/" + aufgabe.getId(), "titel", "Geändert", "prioritaet", "HOCH",
                "status", "ABGESCHLOSSEN", "faelligAm", "2027-01-07");

        assertThat(antwort.ziel()).isEqualTo("/aufgaben/" + aufgabe.getId());
        assertThat(aktuell(aufgabe)).extracting(Aufgabe::getTitel, Aufgabe::getFaelligAm).containsExactly("Geändert", termin);
        assertThat(aktuell(aufgabe).getAbgeschlossenAm()).isNotNull();
    }

    @Test
    void erstellen_mitFehlern_nenntSieAmFeldUndBehaeltDieEingaben() {
        Tag tag = daten.tag(organisation);

        Antwort antwort = browser.sende("/aufgaben", "titel", "", "beschreibung", "Bleibt stehen", "prioritaet", "MITTEL",
                "status", "OFFEN", "faelligAm", "31.31.2026", "tagIds", tag.getId().toString());

        assertThat(antwort.status()).isEqualTo(200);
        assertThat(antwort.text()).contains("Titel darf nicht leer sein", "Bitte ein gültiges Datum angeben", "Bleibt stehen")
                .containsPattern("name=\"tagIds\" value=\"" + tag.getId() + "\"[^>]*checked");
        assertThat(browser.sende("/aufgaben", "titel", "x".repeat(300), "prioritaet", "MITTEL", "status", "OFFEN").text())
                .contains("höchstens 255 Zeichen");
    }

    @Test
    void erstellen_mitInzwischenGeloeschtemTag_behaeltDieUebrigen() {
        Tag vorhanden = daten.tag(organisation);

        browser.sende("/aufgaben", "titel", "Mit Tags", "prioritaet", "MITTEL", "status", "OFFEN",
                "tagIds", vorhanden.getId().toString(), "tagIds", "999999");

        assertThat(browser.hole("/aufgaben?tagId=" + vorhanden.getId()).text()).contains("Mit Tags");
    }

    @Test
    void bearbeiten_mitFehlern_bleibtBeiDerselbenAufgabe() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });

        String seite = browser.sende("/aufgaben/" + aufgabe.getId(), "titel", " ", "prioritaet", "MITTEL", "status", "OFFEN").text();

        assertThat(seite).contains("Aufgabe bearbeiten", "action=\"/aufgaben/" + aufgabe.getId() + "\"");
        assertThat(aktuell(aufgabe).getTitel()).isEqualTo(aufgabe.getTitel());
    }

    @Test
    void statusAendern_imBoard_antwortetOhneSeite() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });

        Antwort antwort = browser.sendeMitKopf("X-Requested-With", "XMLHttpRequest",
                "/aufgaben/" + aufgabe.getId() + "/status", "status", "IN_BEARBEITUNG");

        assertThat(antwort.status()).isEqualTo(204);
        assertThat(aktuell(aufgabe).getStatus()).isEqualTo(AufgabenStatus.IN_BEARBEITUNG);
    }

    @Test
    void statusAendern_ausGefilterterListe_kehrtDorthinZurueck() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });

        Antwort antwort = browser.sendeMitKopf("Referer", browser.basis() + "/aufgaben?status=OFFEN&suche=x",
                "/aufgaben/" + aufgabe.getId() + "/status", "status", "ABGESCHLOSSEN");

        assertThat(antwort.ziel()).isEqualTo("/aufgaben?status=OFFEN&suche=x");
    }

    @Test
    void langeErledigtes_fehltInListeUndBoardBisManEsAnfordert() {
        Aufgabe alt = daten.aufgabe(organisation, a -> {
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
            a.setAbgeschlossenAm(LocalDateTime.now().minusWeeks(9));
        });

        for (String seite : List.of("/aufgaben?prioritaet=MITTEL", "/aufgaben/board?prioritaet=MITTEL")) {
            assertThat(browser.hole(seite).text()).as(seite).doesNotContain(alt.getTitel())
                    .contains("Eine Aufgabe ist seit über acht Wochen erledigt", "href=\"?prioritaet=MITTEL&amp;alle=true\"");
            assertThat(browser.hole(seite + "&alle=true").text()).as(seite)
                    .contains(alt.getTitel(), "name=\"alle\"").doesNotContain("seit über acht Wochen");
        }
        assertThat(browser.hole("/aufgaben/export").text()).contains(alt.getTitel());
    }

    @Test
    void board_zeigtTrotzStatusfilterAlleSpalten() {
        Aufgabe erledigt = daten.aufgabe(organisation, a -> a.setStatus(AufgabenStatus.ABGESCHLOSSEN));

        assertThat(browser.hole("/aufgaben/board?status=OFFEN").text()).contains(erledigt.getTitel());
        assertThat(browser.hole("/aufgaben?status=OFFEN").text()).doesNotContain(erledigt.getTitel());
    }

    @Test
    void detail_bietetBlockerAusDemselbenProjektZuerstAn() {
        Projekt projekt = daten.projekt(organisation, p -> { });
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setProjekt(projekt));
        Aufgabe imProjekt = daten.aufgabe(organisation, a -> a.setProjekt(projekt));
        Aufgabe andere = daten.aufgabe(organisation, a -> { });
        Aufgabe erledigt = daten.aufgabe(organisation, a -> a.setStatus(AufgabenStatus.ABGESCHLOSSEN));

        assertThat(browser.hole("/aufgaben/" + aufgabe.getId()).text()).containsSubsequence(
                "Im selben Projekt", ">" + imProjekt.getTitel() + "</option>", "Weitere Aufgaben", ">" + andere.getTitel() + "</option>")
                .doesNotContain(erledigt.getTitel());
    }

    @Test
    void abhaengigkeit_imKreis_nenntDenGrund() {
        Aufgabe erste = daten.aufgabe(organisation, a -> { });
        Aufgabe zweite = daten.aufgabe(organisation, a -> a.setBlockiertVon(Set.of(erste)));

        browser.sende("/aufgaben/" + erste.getId() + "/abhaengigkeit", "blockiertVonId", zweite.getId().toString());

        assertThat(browser.hole("/aufgaben/" + erste.getId()).text()).contains("„" + zweite.getTitel() + "“ hängt selbst von dieser Aufgabe ab.");
    }

    @Test
    void kommentar_mitHtml_wirdAlsTextAngezeigt() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });

        browser.sende("/aufgaben/" + aufgabe.getId() + "/kommentar", "inhalt", "<script>alert(1)</script>");

        assertThat(browser.hole("/aufgaben/" + aufgabe.getId()).text())
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;").doesNotContain("<script>alert(1)");
    }
}
