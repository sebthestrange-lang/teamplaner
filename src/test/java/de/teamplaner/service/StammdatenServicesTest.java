package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.*;
import de.teamplaner.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Die kleinen Services mit gleichem Aufbau: Teams, Tags, Notizen, Kommentare und Organisationen. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StammdatenServicesTest {

    private static final long ORG_ID = 7L;

    @Mock private TeamRepository teams;
    @Mock private TagRepository tags;
    @Mock private NotizRepository notizen;
    @Mock private KommentarRepository kommentare;
    @Mock private OrganisationRepository organisationen;
    @Mock private OrgContext orgContext;
    @Mock private AuditService auditService;

    private final Organisation eigene = Organisation.builder().id(ORG_ID).name("Eigene").build();

    @BeforeEach
    void vorbereiten() {
        when(orgContext.getOrgId()).thenReturn(ORG_ID);
        when(orgContext.getOrganisation()).thenReturn(eigene);
        when(teams.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(tags.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(notizen.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(kommentare.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(organisationen.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    @Test
    void team_speichernUndLoeschen_nurInDerEigenenOrganisation() {
        TeamService service = new TeamService(teams, orgContext, auditService);
        when(teams.findByIdAndOrganisationId(1L, ORG_ID)).thenReturn(Optional.of(Team.builder().id(1L).build()));

        assertThat(service.speichern(new Team()).getOrganisation()).isEqualTo(eigene);
        service.speichern(Team.builder().id(1L).build());
        service.loeschen(1L);

        verify(auditService).log("Team", null, "CREATE");
        verify(auditService).log("Team", 1L, "UPDATE");
        verify(teams).deleteById(1L);
        assertThatThrownBy(() -> service.loeschen(2L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void tag_speichernUndLoeschen_nurInDerEigenenOrganisation() {
        TagService service = new TagService(tags, orgContext);
        Tag tag = Tag.builder().id(1L).build();
        when(tags.findByIdAndOrganisationId(1L, ORG_ID)).thenReturn(Optional.of(tag));

        assertThat(service.speichern(new Tag()).getOrganisation()).isEqualTo(eigene);
        assertThat(service.speichern(tag).getOrganisation()).isNull();
        service.loeschen(1L);

        verify(tags).delete(tag);
        assertThatThrownBy(() -> service.loeschen(2L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void notiz_hinzufuegen_ordnetTeamOderMitarbeiterZu() {
        NotizService service = new NotizService(notizen, orgContext, auditService);
        Team team = Team.builder().id(1L).build();
        Mitarbeiter anna = Mitarbeiter.builder().id(2L).build();

        service.hinzufuegenFuerTeam("Teamnotiz", team);
        service.hinzufuegenFuerMitarbeiter("Persönlich", anna);

        ArgumentCaptor<Notiz> gespeichert = ArgumentCaptor.forClass(Notiz.class);
        verify(notizen, times(2)).save(gespeichert.capture());
        assertThat(gespeichert.getAllValues()).extracting(Notiz::getInhalt).containsExactly("Teamnotiz", "Persönlich");
        assertThat(gespeichert.getAllValues()).extracting(Notiz::getTeam).containsExactly(team, null);
        assertThat(gespeichert.getAllValues()).extracting(Notiz::getMitarbeiter).containsExactly(null, anna);
        assertThat(gespeichert.getAllValues()).extracting(Notiz::getOrganisation).containsOnly(eigene);
    }

    @Test
    void notiz_loeschen_fremdeNotiz_wirdNichtGefunden() {
        NotizService service = new NotizService(notizen, orgContext, auditService);
        Notiz notiz = Notiz.builder().id(1L).build();
        when(notizen.findByIdAndOrganisationId(1L, ORG_ID)).thenReturn(Optional.of(notiz));

        service.loeschen(1L);

        verify(notizen).delete(notiz);
        assertThatThrownBy(() -> service.loeschen(2L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void kommentar_anlegenUndLoeschen() {
        KommentarService service = new KommentarService(kommentare, orgContext);
        Benutzer mia = Benutzer.builder().id(3L).build();
        Aufgabe aufgabe = Aufgabe.builder().id(4L).build();

        Kommentar kommentar = service.anlegen(aufgabe, mia, "  Passt so  ");
        when(kommentare.findByIdAndOrganisationId(1L, ORG_ID)).thenReturn(Optional.of(kommentar));
        when(kommentare.findByAufgabeIdOrderByErstelltAmAsc(4L)).thenReturn(List.of(kommentar));

        assertThat(kommentar).extracting(Kommentar::getInhalt, Kommentar::getBenutzer, Kommentar::getAufgabe, Kommentar::getOrganisation)
                .containsExactly("Passt so", mia, aufgabe, eigene);
        assertThat(service.fuerAufgabe(4L)).containsExactly(kommentar);
        service.loeschen(1L);
        verify(kommentare).delete(kommentar);
        assertThatThrownBy(() -> service.loeschen(2L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void organisation_speichern_protokolliertAnlageUndAenderung() {
        OrganisationService service = new OrganisationService(organisationen, auditService);

        service.speichern(new Organisation());
        service.speichern(eigene);

        verify(auditService).log("Organisation", null, "CREATE");
        verify(auditService).log("Organisation", ORG_ID, "UPDATE");
    }

    @Test
    void organisation_loeschen_mitVorhandenenDaten_nenntDenGrund() {
        OrganisationService service = new OrganisationService(organisationen, auditService);
        when(organisationen.findById(ORG_ID)).thenReturn(Optional.of(eigene));
        doThrow(new DataIntegrityViolationException("Fremdschlüssel")).when(organisationen).flush();

        assertThatThrownBy(() -> service.loeschen(ORG_ID))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("„Eigene“ kann nicht gelöscht werden");
        verify(auditService, never()).log(any(), any(), any());
        assertThatThrownBy(() -> service.loeschen(1L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void organisation_loeschen_ohneDaten_wirdProtokolliert() {
        OrganisationService service = new OrganisationService(organisationen, auditService);
        when(organisationen.findById(ORG_ID)).thenReturn(Optional.of(eigene));

        service.loeschen(ORG_ID);

        verify(organisationen).delete(eigene);
        verify(auditService).log("Organisation", ORG_ID, "DELETE");
    }
}
