package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Team;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.repository.AufgabeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AufgabeServiceTest {

    private static final long ORG_ID = 7L;

    @Mock private AufgabeRepository aufgabeRepository;
    @Mock private OrgContext orgContext;
    @Mock private AuditService auditService;
    @InjectMocks private AufgabeService service;

    private final Organisation eigeneOrganisation = Organisation.builder().id(ORG_ID).name("Eigene").build();

    @BeforeEach
    void vorbereiten() {
        when(orgContext.getOrgId()).thenReturn(ORG_ID);
        when(orgContext.getOrganisation()).thenReturn(eigeneOrganisation);
        when(aufgabeRepository.save(any())).thenAnswer(aufruf -> {
            Aufgabe aufgabe = aufruf.getArgument(0);
            if (aufgabe.getId() == null) aufgabe.setId(99L);
            return aufgabe;
        });
    }

    private Aufgabe vorhanden(long id, AufgabenStatus status) {
        Aufgabe aufgabe = Aufgabe.builder().id(id).titel("Aufgabe " + id).status(status).prioritaet(Prioritaet.MITTEL).build();
        when(aufgabeRepository.findByIdAndOrganisationId(id, ORG_ID)).thenReturn(Optional.of(aufgabe));
        return aufgabe;
    }

    @Test
    void speichern_neueAufgabe_gehoertZurEigenenOrganisation() {
        Aufgabe gespeichert = service.speichern(Aufgabe.builder().titel("Neu").status(AufgabenStatus.OFFEN).build());

        assertThat(gespeichert.getOrganisation()).isEqualTo(eigeneOrganisation);
        verify(auditService).log("Aufgabe", 99L, "CREATE");
    }

    @Test
    void speichern_vorhandeneAufgabe_wirdAlsAenderungProtokolliert() {
        service.speichern(vorhanden(1, AufgabenStatus.OFFEN));

        verify(orgContext, never()).getOrganisation();
        verify(auditService).log("Aufgabe", 1L, "UPDATE");
    }

    @Test
    void speichern_direktAlsAbgeschlossen_erhaeltAbschlussdatum() {
        Aufgabe gespeichert = service.speichern(Aufgabe.builder().titel("Fertig").status(AufgabenStatus.ABGESCHLOSSEN).build());

        assertThat(gespeichert.getAbgeschlossenAm()).isNotNull();
    }

    @Test
    void statusAendern_abschliessenUndWiederOeffnen_setztUndEntferntAbschlussdatum() {
        Aufgabe aufgabe = vorhanden(1, AufgabenStatus.OFFEN);

        assertThat(service.statusAendern(1L, AufgabenStatus.ABGESCHLOSSEN).getAbgeschlossenAm()).isNotNull();
        assertThat(service.statusAendern(1L, AufgabenStatus.IN_BEARBEITUNG).getAbgeschlossenAm()).isNull();
        assertThat(aufgabe.getStatus()).isEqualTo(AufgabenStatus.IN_BEARBEITUNG);
    }

    @Test
    void statusAendern_bereitsAbgeschlossen_behaeltDasErsteAbschlussdatum() {
        LocalDateTime zuerst = LocalDateTime.of(2026, 1, 2, 3, 4);
        vorhanden(1, AufgabenStatus.ABGESCHLOSSEN).setAbgeschlossenAm(zuerst);

        assertThat(service.statusAendern(1L, AufgabenStatus.ABGESCHLOSSEN).getAbgeschlossenAm()).isEqualTo(zuerst);
    }

    @Test
    void abhaengigkeitHinzufuegen_undEntfernen_aendertDieBlocker() {
        Aufgabe aufgabe = vorhanden(1, AufgabenStatus.OFFEN);
        Aufgabe blocker = vorhanden(2, AufgabenStatus.OFFEN);

        service.abhaengigkeitHinzufuegen(1L, 2L);
        assertThat(aufgabe.getBlockiertVon()).containsExactly(blocker);

        service.abhaengigkeitEntfernen(1L, 2L);
        assertThat(aufgabe.getBlockiertVon()).isEmpty();
    }

    @Test
    void abhaengigkeitHinzufuegen_mitSichSelbst_wirdAbgelehnt() {
        assertThatThrownBy(() -> service.abhaengigkeitHinzufuegen(1L, 1L))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("nicht selbst blockieren");
    }

    @Test
    void abhaengigkeitHinzufuegen_ueberMehrereEckenImKreis_wirdAbgelehnt() {
        Aufgabe erste = vorhanden(1, AufgabenStatus.OFFEN);
        Aufgabe zweite = vorhanden(2, AufgabenStatus.OFFEN);
        Aufgabe dritte = vorhanden(3, AufgabenStatus.OFFEN);
        zweite.getBlockiertVon().add(erste);
        dritte.getBlockiertVon().add(zweite);

        assertThatThrownBy(() -> service.abhaengigkeitHinzufuegen(1L, 3L))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Aufgabe 3");
        assertThat(erste.getBlockiertVon()).isEmpty();
    }

    @Test
    void loeschen_entferntUndProtokolliert() {
        vorhanden(1, AufgabenStatus.OFFEN);

        service.loeschen(1L);

        verify(aufgabeRepository).deleteById(1L);
        verify(auditService).log("Aufgabe", 1L, "DELETE");
    }

    @Test
    void loeschen_aufgabeEinerAnderenOrganisation_wirdNichtGefunden() {
        assertThatThrownBy(() -> service.loeschen(5L)).isInstanceOf(EntityNotFoundException.class);
        verify(aufgabeRepository, never()).deleteById(any());
    }

    @Test
    void isUeberfaellig_nurFuerVergangeneTermineOffenerAufgaben() {
        LocalDate gestern = LocalDate.now().minusDays(1);

        assertThat(service.isUeberfaellig(mitTermin(AufgabenStatus.OFFEN, gestern))).isTrue();
        assertThat(service.isUeberfaellig(mitTermin(AufgabenStatus.OFFEN, LocalDate.now()))).isFalse();
        assertThat(service.isUeberfaellig(mitTermin(AufgabenStatus.ABGESCHLOSSEN, gestern))).isFalse();
        assertThat(service.isUeberfaellig(mitTermin(AufgabenStatus.OFFEN, null))).isFalse();
    }

    private Aufgabe mitTermin(AufgabenStatus status, LocalDate faelligAm) {
        return Aufgabe.builder().status(status).faelligAm(faelligAm).build();
    }

    @Test
    void terminieren_ruecktDenBeginnAufDieFaelligkeitVorWennErDanachLaege() {
        Aufgabe aufgabe = vorhanden(1, AufgabenStatus.OFFEN);
        LocalDate montag = LocalDate.of(2027, 1, 4);

        service.terminieren(1L, montag, montag.plusDays(4));
        assertThat(aufgabe).extracting(Aufgabe::getBeginnAm, Aufgabe::getFaelligAm).containsExactly(montag, montag.plusDays(4));

        service.terminieren(1L, montag, montag.minusDays(3));
        assertThat(aufgabe).extracting(Aufgabe::getBeginnAm, Aufgabe::getFaelligAm).containsOnly(montag.minusDays(3));
        assertThat(aufgabe.isZeitraumGueltig()).isTrue();
    }

    @Test
    void terminieren_ohneFaelligkeit_behaeltDenBeginn() {
        Aufgabe aufgabe = vorhanden(1, AufgabenStatus.OFFEN);

        service.terminieren(1L, LocalDate.of(2027, 1, 4), null);

        assertThat(aufgabe).extracting(Aufgabe::getBeginnAm, Aufgabe::getFaelligAm).containsExactly(LocalDate.of(2027, 1, 4), null);
        assertThat(aufgabe.isZeitraumGueltig()).isTrue();
    }

    @Test
    void anzahlOffen_zaehltOffeneUndBegonneneAufgaben() {
        when(aufgabeRepository.countByOrganisationIdAndStatus(ORG_ID, AufgabenStatus.OFFEN)).thenReturn(3L);
        when(aufgabeRepository.countByOrganisationIdAndStatus(ORG_ID, AufgabenStatus.IN_BEARBEITUNG)).thenReturn(2L);

        assertThat(service.anzahlOffen()).isEqualTo(5);
        assertThat(service.anzahlNachStatus(AufgabenStatus.OFFEN)).isEqualTo(3);
    }

    @Test
    void auslastungFuerTeam_berechnetAnteilDerAktivenAufgaben() {
        Team team = Team.builder().id(4L).build();
        when(aufgabeRepository.countByTeamAndStatus(team, AufgabenStatus.OFFEN)).thenReturn(2L);
        when(aufgabeRepository.countByTeamAndStatus(team, AufgabenStatus.IN_BEARBEITUNG)).thenReturn(1L);
        when(aufgabeRepository.countByTeamAndStatus(team, AufgabenStatus.ABGESCHLOSSEN)).thenReturn(1L);

        assertThat(service.auslastungFuerTeam(team).auslastungProzent()).isEqualTo(75);
        assertThat(service.auslastungFuerTeam(team).bootstrapFarbe()).isEqualTo("warning");
    }
}
