package de.teamplaner.repository;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.dto.TodoFilterDTO;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Todo;
import de.teamplaner.service.TodoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
@Transactional
class TodoAbfragenTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Autowired private Testdaten daten;
    @Autowired private TodoService service;

    private Todo ueberfaellig;
    private Todo heute;
    private Todo ohneDatum;
    private Todo erledigt;

    @BeforeEach
    void vorbereiten() {
        daten.todo(daten.organisation(), t -> t.setFaelligAm(HEUTE));
        Organisation organisation = daten.angemeldeteOrganisation();
        ohneDatum = daten.todo(organisation, t -> { t.setTitel("Müll"); t.setPrioritaet(5); });
        heute = daten.todo(organisation, t -> { t.setTitel("Blumen"); t.setPrioritaet(1); t.setFaelligAm(HEUTE); });
        ueberfaellig = daten.todo(organisation, t -> { t.setTitel("Post"); t.setPrioritaet(1); t.setFaelligAm(HEUTE.minusDays(1)); });
        erledigt = daten.todo(organisation, t -> { t.setTitel("Altmüll"); t.setErledigt(true); t.setFaelligAm(HEUTE.minusDays(1)); });
    }

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    private List<Todo> gefiltert(String status, String suche) {
        TodoFilterDTO filter = new TodoFilterDTO();
        filter.setStatus(status);
        filter.setSuche(suche);
        return service.mitFilter(filter);
    }

    @Test
    void mitFilter_status_liefertNurPassendeTodosNachDringlichkeit() {
        assertThat(gefiltert(null, null)).containsExactly(ueberfaellig, heute, erledigt, ohneDatum);
        assertThat(gefiltert("offen", null)).containsExactly(ueberfaellig, heute, ohneDatum);
        assertThat(gefiltert("erledigt", null)).containsExactly(erledigt);
        assertThat(gefiltert("ueberfaellig", null)).containsExactly(ueberfaellig);
        assertThat(gefiltert("heute", null)).containsExactly(heute);
    }

    @Test
    void mitFilter_sucheUndStatus_wirkenZusammen() {
        assertThat(gefiltert("", "MÜLL")).containsExactly(erledigt, ohneDatum);
        assertThat(gefiltert("offen", "müll")).containsExactly(ohneDatum);
    }

    @Test
    void kennzahlen_zaehlenNurOffeneDerEigenenOrganisation() {
        assertThat(service.alle()).hasSize(4);
        assertThat(service.alleOffen()).containsExactly(ueberfaellig, heute, ohneDatum);
        assertThat(service.alleErledigt()).containsExactly(erledigt);
        assertThat(service.heuteFaellig()).containsExactly(heute);
        assertThat(service.anzahlOffen()).isEqualTo(3);
        assertThat(service.anzahlUeberfaellig()).isEqualTo(1);
        assertThat(service.anzahlHeuteFaellig()).isEqualTo(1);
    }

    @Test
    void faelligZwischen_enthaeltAuchErledigteUndSortiertNachTitel() {
        assertThat(service.faelligZwischen(HEUTE.minusDays(1), HEUTE)).containsExactly(erledigt, heute, ueberfaellig);
    }
}
