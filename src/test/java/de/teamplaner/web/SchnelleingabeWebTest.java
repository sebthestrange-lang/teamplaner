package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.model.enums.TodoWiederholung;
import de.teamplaner.service.AufgabeService;
import de.teamplaner.service.TodoService;
import de.teamplaner.web.Testbrowser.Antwort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class SchnelleingabeWebTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeService aufgaben;
    @Autowired private TodoService todos;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        Benutzer manager = daten.benutzer(Rolle.MANAGER, organisation);
        browser = Testbrowser.angemeldet(port, manager);
        Testdaten.anmelden(manager.getBenutzername());
    }

    private String vorschau(String art, String text) {
        Antwort antwort = browser.hole("/" + art + "/schnell/vorschau?titel=" + URLEncoder.encode(text, StandardCharsets.UTF_8));
        assertThat(antwort.status()).isEqualTo(200);
        return antwort.text();
    }

    @Test
    void aufgabe_ausEinerZeile_bekommtAlleAngabenUndDieListeBleibtGefiltert() {
        Mitarbeiter mia = daten.mitarbeiter(organisation, m -> { });
        Projekt projekt = daten.projekt(organisation, p -> { });
        Tag tag = daten.tag(organisation);

        Antwort antwort = browser.sendeMitKopf("Referer", browser.basis() + "/aufgaben?status=OFFEN", "/aufgaben/schnell",
                "titel", "Angebot schreiben morgen !hoch @Mia #" + tag.getName() + " +" + projekt.getName());

        assertThat(antwort.ziel()).isEqualTo("/aufgaben?status=OFFEN");
        assertThat(browser.hole(antwort.ziel()).text()).contains("„Angebot schreiben“ wurde angelegt.");
        Aufgabe neu = aufgaben.alleAufgaben().get(0);
        assertThat(neu.getFaelligAm()).isEqualTo(LocalDate.now().plusDays(1));
        assertThat(neu.getMitarbeiter().getId()).isEqualTo(mia.getId());
        assertThat(neu.getProjekt().getId()).isEqualTo(projekt.getId());
        assertThat(browser.hole("/aufgaben?tagId=" + tag.getId()).text()).contains("Angebot schreiben");
    }

    @Test
    void todo_mitWiederholung_wirdAngelegt() {
        assertThat(browser.sende("/todos/schnell", "titel", "Blumen gießen jede Woche !2").ziel()).isEqualTo("/todos");

        assertThat(todos.alle()).singleElement().extracting(Todo::getTitel, Todo::getWiederholung, Todo::getPrioritaet, Todo::getFaelligAm)
                .containsExactly("Blumen gießen", TodoWiederholung.WOECHENTLICH, 2, LocalDate.now());
    }

    @Test
    void imHintergrundAngelegt_nenntAdresseUndTitel() {
        Antwort antwort = browser.sendeMitKopf("X-Requested-With", "XMLHttpRequest", "/aufgaben/schnell", "titel", "Prüfung bis morgen");

        assertThat(antwort.status()).isEqualTo(201);
        assertThat(antwort.text()).isEqualTo("Prüfung");
        assertThat(browser.hole(antwort.ziel()).text()).contains("Prüfung");
        assertThat(browser.sendeMitKopf("X-Requested-With", "XMLHttpRequest", "/todos/schnell", "titel", "Milch").status()).isEqualTo(201);
        assertThat(browser.sendeMitKopf("X-Requested-With", "XMLHttpRequest", "/todos/schnell", "titel", " ").status()).isEqualTo(400);
    }

    @Test
    void leererOderZuLangerTitel_nenntDenGrundUndLegtNichtsAn() {
        for (String art : new String[]{"aufgaben", "todos"}) {
            browser.sende("/" + art + "/schnell", "titel", " ");
            assertThat(browser.hole("/" + art).text()).contains("Titel darf nicht leer sein");
            browser.sende("/" + art + "/schnell", "titel", "x".repeat(256));
            assertThat(browser.hole("/" + art).text()).contains("Titel darf höchstens 255 Zeichen haben");
        }
        assertThat(aufgaben.alleAufgaben()).isEmpty();
        assertThat(todos.alle()).isEmpty();
    }

    @Test
    void vorschau_zeigtErkanntesUndVorschlaege() {
        Mitarbeiter mia = daten.mitarbeiter(organisation, m -> { });

        assertThat(vorschau("aufgaben", "Angebot #Fehlt 15.1.2099 @Mia !kritisch"))
                .contains("Angebot #Fehlt", "Do., 15.01.2099", "Kritisch", mia.getVollstaendigerName(), "„#Fehlt“ passt zu keinem");
        assertThat(vorschau("aufgaben", "Angebot @Mi")).contains("data-vorschlag=\"@" + mia.getVollstaendigerName() + "\"");
        assertThat(vorschau("todos", "Blumen jeden Tag !hoch")).contains("Täglich", "Priorität 2");
        assertThat(vorschau("aufgaben", "")).doesNotContain("badge");
    }

    @Test
    void vorschau_mitHtmlImText_bleibtText() {
        assertThat(vorschau("aufgaben", "<img src=x onerror=alert(1)> morgen @<b>x")).doesNotContain("<img", "<b>x");
    }

    @Test
    void namenAndererOrganisationen_werdenWederErkanntNochVorgeschlagen() {
        Mitarbeiter fremder = daten.mitarbeiter(daten.organisation(), m -> m.setVorname("Xenia"));

        assertThat(vorschau("aufgaben", "Angebot @Xen")).doesNotContain(fremder.getNachname()).contains("passt zu keinem");
        browser.sende("/aufgaben/schnell", "titel", "Angebot @Xenia", "mitarbeiter", fremder.getId().toString());

        assertThat(aufgaben.alleAufgaben()).singleElement().extracting(Aufgabe::getTitel, Aufgabe::getMitarbeiter)
                .containsExactly("Angebot @Xenia", null);
    }

    @Test
    void leser_kannNichtsAnlegen() {
        Testbrowser leser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.LESER, organisation));

        assertThat(leser.sende("/aufgaben/schnell", "titel", "x").status()).isEqualTo(403);
        assertThat(leser.sende("/todos/schnell", "titel", "x").status()).isEqualTo(403);
        assertThat(leser.hole("/todos").text()).doesNotContain("/todos/schnell");
    }
}
