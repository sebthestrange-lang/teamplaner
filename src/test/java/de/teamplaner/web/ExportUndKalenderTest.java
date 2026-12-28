package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.web.Testbrowser.Antwort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class ExportUndKalenderTest {

    private static final LocalDate TERMIN = LocalDate.of(2031, 5, 14);

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.LESER, organisation));
    }

    @ParameterizedTest
    @CsvSource({"aufgaben, ID;Titel;Projekt", "projekte, ID;Name;Beschreibung", "mitarbeiter, ID;Vorname;Nachname", "todos, ID;Titel;Beschreibung"})
    void export_jeListe_hatKopfzeileUndGleichVieleSpaltenJeZeile(String liste, String kopfzeile) {
        daten.aufgabe(organisation, a -> { });
        daten.projekt(organisation, p -> { });
        daten.mitarbeiter(organisation, m -> { });
        daten.todo(organisation, t -> { });

        Antwort antwort = browser.hole("/" + liste + "/export");

        assertThat(antwort.kopf().firstValue("Content-Type").orElseThrow()).startsWith("text/csv");
        assertThat(antwort.kopf().firstValue("Content-Disposition").orElseThrow()).isEqualTo("attachment; filename=\"" + liste + ".csv\"");
        List<String> zeilen = antwort.text().lines().toList();
        assertThat(zeilen).hasSize(2);
        assertThat(zeilen.get(0)).startsWith("\uFEFF" + kopfzeile);
        assertThat(zeilen).extracting(zeile -> zeile.split(";", -1).length).containsOnly(zeilen.get(0).split(";", -1).length);
    }

    @Test
    void export_uebernimmtDenFilterDerListe() {
        Aufgabe offen = daten.aufgabe(organisation, a -> { });
        Aufgabe fertig = daten.aufgabe(organisation, a -> a.setStatus(AufgabenStatus.ABGESCHLOSSEN));

        assertThat(browser.hole("/aufgaben/export?status=OFFEN").text()).contains(offen.getTitel()).doesNotContain(fertig.getTitel());
    }

    @Test
    void kalender_zeigtFaelligkeitenAmRichtigenTag() {
        Projekt projekt = daten.projekt(organisation, p -> p.setFaelligAm(TERMIN));
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setFaelligAm(TERMIN));
        Todo todo = daten.todo(organisation, t -> t.setFaelligAm(TERMIN.plusDays(1)));

        String monat = browser.hole("/kalender?monat=2031-05").text();

        assertThat(monat).contains("Mai 2031", "href=\"/kalender?monat=2031-04\"", "href=\"/kalender?monat=2031-06\"");
        assertThat(tag(monat, TERMIN)).contains(projekt.getName(), "href=\"/projekte/" + projekt.getId() + "\"",
                aufgabe.getTitel(), "href=\"/aufgaben/" + aufgabe.getId() + "\"").doesNotContain(todo.getTitel());
        assertThat(tag(monat, TERMIN.plusDays(1))).contains(todo.getTitel()).doesNotContain(aufgabe.getTitel());
        assertThat(browser.hole("/kalender?monat=2031-07").text()).doesNotContain(aufgabe.getTitel());
    }

    @Test
    void kalender_ohneAngabe_zeigtHeute() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setFaelligAm(LocalDate.now()));

        assertThat(tag(browser.hole("/kalender").text(), LocalDate.now())).contains(aufgabe.getTitel());
    }

    /** Ausschnitt der Seite vom gesuchten bis zum folgenden Tag. */
    private static String tag(String seite, LocalDate datum) {
        String beginn = "datetime=\"" + datum + "\"";
        assertThat(seite).contains(beginn);
        return seite.substring(seite.indexOf(beginn)).split("<time", 2)[0];
    }
}
