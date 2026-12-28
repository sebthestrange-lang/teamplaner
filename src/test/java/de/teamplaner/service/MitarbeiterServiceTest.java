package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Team;
import de.teamplaner.repository.MitarbeiterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MitarbeiterServiceTest {

    private static final long ORG_ID = 7L;

    @Mock private MitarbeiterRepository mitarbeiterRepository;
    @Mock private OrgContext orgContext;
    @Mock private AuditService auditService;
    @InjectMocks private MitarbeiterService service;

    private final Team backend = Team.builder().id(1L).name("Backend").build();
    private final Team design = Team.builder().id(2L).name("Design").build();
    private final Mitarbeiter anna = Mitarbeiter.builder().id(3L).vorname("Anna").nachname("Müller").team(backend).build();

    @BeforeEach
    void vorbereiten() {
        when(orgContext.getOrgId()).thenReturn(ORG_ID);
        when(mitarbeiterRepository.findByIdAndOrganisationId(3L, ORG_ID)).thenReturn(Optional.of(anna));
        when(mitarbeiterRepository.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    @Test
    void ausTeamEntfernen_mitgliedDesTeams_verliertZuordnung() {
        service.ausTeamEntfernen(3L, backend);

        assertThat(anna.getTeam()).isNull();
    }

    @Test
    void ausTeamEntfernen_ueberFalschesTeam_laesstZuordnungBestehen() {
        assertThatThrownBy(() -> service.ausTeamEntfernen(3L, design))
                .isInstanceOf(IllegalStateException.class).hasMessage("Anna Müller gehört nicht zum Team Design.");
        assertThat(anna.getTeam()).isEqualTo(backend);
    }

    @Test
    void zuTeamZuweisen_setztNeuesTeam() {
        service.zuTeamZuweisen(3L, design);

        assertThat(anna.getTeam()).isEqualTo(design);
        verify(mitarbeiterRepository).save(anna);
    }

    @Test
    void speichern_neuerMitarbeiter_gehoertZurEigenenOrganisation() {
        Organisation eigene = Organisation.builder().id(ORG_ID).build();
        when(orgContext.getOrganisation()).thenReturn(eigene);

        assertThat(service.speichern(new Mitarbeiter()).getOrganisation()).isEqualTo(eigene);
        service.speichern(anna);

        verify(auditService).log("Mitarbeiter", null, "CREATE");
        verify(auditService).log("Mitarbeiter", 3L, "UPDATE");
    }

    @Test
    void loeschen_nurEigeneMitarbeiter() {
        service.loeschen(3L);

        verify(mitarbeiterRepository).deleteById(3L);
        assertThatThrownBy(() -> service.loeschen(4L)).isInstanceOf(EntityNotFoundException.class);
        verify(mitarbeiterRepository, never()).deleteById(4L);
    }

    @Test
    void anzahl_zaehltNurDieEigeneOrganisation() {
        when(mitarbeiterRepository.countByOrganisationId(ORG_ID)).thenReturn(4L);

        assertThat(service.anzahl()).isEqualTo(4);
    }
}
