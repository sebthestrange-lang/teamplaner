package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.TodoWiederholung;
import de.teamplaner.repository.TodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TodoServiceTest {

    private static final long ORG_ID = 7L;

    @Mock private TodoRepository todoRepository;
    @Mock private OrgContext orgContext;
    @Mock private AuditService auditService;
    @InjectMocks private TodoService service;

    private final Organisation eigeneOrganisation = Organisation.builder().id(ORG_ID).name("Eigene").build();

    @BeforeEach
    void vorbereiten() {
        when(orgContext.getOrgId()).thenReturn(ORG_ID);
        when(orgContext.getOrganisation()).thenReturn(eigeneOrganisation);
        when(todoRepository.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    private Todo vorhanden(TodoWiederholung wiederholung, LocalDate faelligAm) {
        Todo todo = Todo.builder().id(1L).titel("Müll").beschreibung("Tonne").prioritaet(2)
                .wiederholung(wiederholung).faelligAm(faelligAm).organisation(eigeneOrganisation).build();
        when(todoRepository.findByIdAndOrganisationId(1L, ORG_ID)).thenReturn(Optional.of(todo));
        return todo;
    }

    /** Erledigt das Todo und liefert den dabei angelegten Nachfolger. */
    private Todo nachfolger() {
        service.erledigtToggle(1L);
        ArgumentCaptor<Todo> gespeichert = ArgumentCaptor.forClass(Todo.class);
        verify(todoRepository, times(2)).save(gespeichert.capture());
        return gespeichert.getAllValues().get(1);
    }

    @Test
    void erledigtToggle_erledigtUndOeffnetWieder() {
        Todo todo = vorhanden(TodoWiederholung.KEINE, null);

        service.erledigtToggle(1L);
        assertThat(todo.isErledigt()).isTrue();
        assertThat(todo.getErledigtAm()).isNotNull();

        service.erledigtToggle(1L);
        assertThat(todo.isErledigt()).isFalse();
        assertThat(todo.getErledigtAm()).isNull();
    }

    @Test
    void erledigtToggle_ohneWiederholung_legtKeinenNachfolgerAn() {
        vorhanden(TodoWiederholung.KEINE, LocalDate.now());

        service.erledigtToggle(1L);

        verify(todoRepository, times(1)).save(any());
    }

    @ParameterizedTest(name = "{0}, vor {1} Tagen fällig -> in {2} Tagen")
    @CsvSource({"TAEGLICH, 0, 1", "TAEGLICH, 10, 1", "TAEGLICH, -3, 4", "WOECHENTLICH, 0, 7", "WOECHENTLICH, 3, 4", "WOECHENTLICH, 15, 6"})
    void erledigtToggle_legtNaechstenTerminNachHeuteAn(TodoWiederholung wiederholung, int vorTagen, int inTagen) {
        vorhanden(wiederholung, LocalDate.now().minusDays(vorTagen));

        Todo nachfolger = nachfolger();

        assertThat(nachfolger.getFaelligAm()).isEqualTo(LocalDate.now().plusDays(inTagen));
        assertThat(nachfolger.isErledigt()).isFalse();
        assertThat(nachfolger).extracting(Todo::getTitel, Todo::getBeschreibung, Todo::getPrioritaet, Todo::getOrganisation)
                .containsExactly("Müll", "Tonne", 2, eigeneOrganisation);
    }

    @Test
    void erledigtToggle_monatlichAmLetztenTag_bleibtAmMonatsende() {
        vorhanden(TodoWiederholung.MONATLICH, LocalDate.of(2024, 1, 31));

        LocalDate termin = nachfolger().getFaelligAm();

        assertThat(termin).isAfter(LocalDate.now()).isBeforeOrEqualTo(LocalDate.now().plusMonths(1).plusDays(3));
        assertThat(termin.getDayOfMonth()).isEqualTo(termin.lengthOfMonth());
    }

    @Test
    void erledigtToggle_ohneTermin_rechnetAbHeute() {
        vorhanden(TodoWiederholung.WOECHENTLICH, null);

        assertThat(nachfolger().getFaelligAm()).isEqualTo(LocalDate.now().plusWeeks(1));
    }

    @Test
    void erledigtToggle_nachfolgerGibtEsSchon_legtKeinenZweitenAn() {
        vorhanden(TodoWiederholung.TAEGLICH, LocalDate.now());
        when(todoRepository.existsByOrganisationIdAndTitelAndWiederholungAndFaelligAmAndErledigtFalse(
                ORG_ID, "Müll", TodoWiederholung.TAEGLICH, LocalDate.now().plusDays(1))).thenReturn(true);

        service.erledigtToggle(1L);

        verify(todoRepository, times(1)).save(any());
    }

    @Test
    void speichern_neuesTodo_gehoertZurEigenenOrganisation() {
        assertThat(service.speichern(new Todo()).getOrganisation()).isEqualTo(eigeneOrganisation);
        verify(auditService).log("Todo", null, "CREATE");
    }

    @Test
    void loeschen_todoEinerAnderenOrganisation_wirdNichtGefunden() {
        assertThatThrownBy(() -> service.loeschen(5L)).isInstanceOf(EntityNotFoundException.class);
        verify(todoRepository, never()).deleteById(any());
    }

    @Test
    void loeschen_entferntUndProtokolliert() {
        vorhanden(TodoWiederholung.KEINE, null);

        service.loeschen(1L);

        verify(todoRepository).deleteById(1L);
        verify(auditService).log("Todo", 1L, "DELETE");
    }

    @Test
    void isUeberfaellig_nurFuerVergangeneTermineOffenerTodos() {
        LocalDate gestern = LocalDate.now().minusDays(1);

        assertThat(service.isUeberfaellig(Todo.builder().faelligAm(gestern).build())).isTrue();
        assertThat(service.isUeberfaellig(Todo.builder().faelligAm(gestern).erledigt(true).build())).isFalse();
        assertThat(service.isUeberfaellig(Todo.builder().faelligAm(LocalDate.now()).build())).isFalse();
        assertThat(service.isUeberfaellig(new Todo())).isFalse();
    }
}
