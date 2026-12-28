package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.model.enums.TodoWiederholung;
import de.teamplaner.repository.TodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class TodoWebTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private TodoRepository todos;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, organisation));
    }

    @Test
    void liste_sucheUndStatusfilter_wirkenZusammenUndBleibenErhalten() {
        Todo offen = daten.todo(organisation, t -> t.setTitel("Müll offen"));
        Todo erledigt = daten.todo(organisation, t -> {
            t.setTitel("Müll erledigt");
            t.setErledigt(true);
        });

        String seite = browser.hole("/todos?status=offen&suche=m%C3%BCll").text();

        assertThat(seite).contains(offen.getTitel()).doesNotContain(erledigt.getTitel());
        assertThat(seite).containsPattern("name=\"status\"[^>]*value=\"offen\"").contains("value=\"müll\"")
                .contains("/todos?status=erledigt&amp;suche=m%C3%BCll");
    }

    @Test
    void erstellenUndBearbeiten_mitFehlern_bleibenImFormular() {
        Todo todo = daten.todo(organisation, t -> { });

        assertThat(browser.sende("/todos", "titel", "", "prioritaet", "0").text())
                .contains("Neues Todo", "Titel darf nicht leer sein", "Priorität muss mindestens 1 sein");
        assertThat(browser.sende("/todos/" + todo.getId() + "/bearbeiten", "titel", "", "prioritaet", "1").text())
                .contains("Todo bearbeiten", "action=\"/todos/" + todo.getId() + "/bearbeiten\"");
    }

    @Test
    void bearbeiten_behaeltDieFaelligkeit() {
        Todo todo = daten.todo(organisation, t -> t.setFaelligAm(LocalDate.of(2027, 1, 7)));
        String formular = "/todos/" + todo.getId() + "/bearbeiten";
        assertThat(browser.hole(formular).text()).contains("value=\"2027-01-07\"");

        browser.sende(formular, "titel", "Umbenannt", "prioritaet", "2", "faelligAm", "2027-01-07");

        assertThat(todos.findById(todo.getId()).orElseThrow())
                .extracting(Todo::getTitel, Todo::getFaelligAm).containsExactly("Umbenannt", LocalDate.of(2027, 1, 7));
    }

    @Test
    void erledigt_ausGefilterterListe_kehrtDorthinZurueck() {
        Todo todo = daten.todo(organisation, t -> { });

        assertThat(browser.sendeMitKopf("Referer", browser.basis() + "/todos?status=heute", "/todos/" + todo.getId() + "/erledigt").ziel())
                .isEqualTo("/todos?status=heute");
        assertThat(todos.findById(todo.getId()).orElseThrow().isErledigt()).isTrue();
    }

    @Test
    void wiederkehrendesTodo_erneutErledigt_hatNurEinenNachfolger() {
        Todo todo = daten.todo(organisation, t -> {
            t.setWiederholung(TodoWiederholung.TAEGLICH);
            t.setFaelligAm(LocalDate.now().minusDays(10));
        });

        for (int i = 0; i < 3; i++) {
            browser.sende("/todos/" + todo.getId() + "/erledigt");
        }

        assertThat(todos.findAll().stream().filter(t -> t.getTitel().equals(todo.getTitel()) && !t.isErledigt()))
                .singleElement().extracting(Todo::getFaelligAm).isEqualTo(LocalDate.now().plusDays(1));
    }
}
