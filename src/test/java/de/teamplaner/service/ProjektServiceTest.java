package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.repository.ProjektRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjektServiceTest {

    private static final long ORG_ID = 7L;

    @Mock private ProjektRepository projektRepository;
    @Mock private AufgabeRepository aufgabeRepository;
    @Mock private OrgContext orgContext;
    @Mock private AuditService auditService;
    @InjectMocks private ProjektService service;

    private final Mitarbeiter anna = Mitarbeiter.builder().id(1L).build();
    private final Mitarbeiter bernd = Mitarbeiter.builder().id(2L).build();

    private Aufgabe aufgabe(Mitarbeiter mitarbeiter, AufgabenStatus status) {
        return Aufgabe.builder().mitarbeiter(mitarbeiter).status(status).build();
    }

    @Test
    void speichern_neuesProjekt_gehoertZurEigenenOrganisation() {
        Organisation eigene = Organisation.builder().id(ORG_ID).build();
        when(orgContext.getOrganisation()).thenReturn(eigene);
        when(projektRepository.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));

        assertThat(service.speichern(new Projekt()).getOrganisation()).isEqualTo(eigene);
        verify(auditService).log("Projekt", null, "CREATE");
    }

    @Test
    void speichern_vorhandenesProjekt_wirdAlsAenderungProtokolliert() {
        when(projektRepository.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));

        service.speichern(Projekt.builder().id(3L).build());

        verify(auditService).log("Projekt", 3L, "UPDATE");
    }

    @Test
    void loeschen_nurEigeneProjekte() {
        when(orgContext.getOrgId()).thenReturn(ORG_ID);
        when(projektRepository.findByIdAndOrganisationId(3L, ORG_ID)).thenReturn(Optional.of(new Projekt()));
        when(projektRepository.findByIdAndOrganisationId(4L, ORG_ID)).thenReturn(Optional.empty());

        service.loeschen(3L);

        verify(projektRepository).deleteById(3L);
        assertThatThrownBy(() -> service.loeschen(4L)).isInstanceOf(EntityNotFoundException.class);
        verify(projektRepository, never()).deleteById(4L);
    }

    @Test
    void getBeteiligteMitarbeiter_nenntJedenEinmalUndLaesstUnzugewieseneAus() {
        when(aufgabeRepository.findByProjektId(3L)).thenReturn(List.of(
                aufgabe(anna, AufgabenStatus.OFFEN), aufgabe(null, AufgabenStatus.OFFEN),
                aufgabe(bernd, AufgabenStatus.OFFEN), aufgabe(anna, AufgabenStatus.ABGESCHLOSSEN)));

        assertThat(service.getBeteiligteMitarbeiter(3L)).containsExactly(anna, bernd);
    }

    @Test
    void getAufgabenStatistikJeMitarbeiter_trenntOffeneUndErledigte() {
        when(aufgabeRepository.findByProjektId(3L)).thenReturn(List.of(
                aufgabe(anna, AufgabenStatus.OFFEN), aufgabe(anna, AufgabenStatus.IN_BEARBEITUNG),
                aufgabe(anna, AufgabenStatus.ABGESCHLOSSEN), aufgabe(null, AufgabenStatus.OFFEN)));

        assertThat(service.getAufgabenStatistikJeMitarbeiter(3L))
                .isEqualTo(Map.of(1L, Map.of("offen", 2L, "erledigt", 1L)));
    }
}
