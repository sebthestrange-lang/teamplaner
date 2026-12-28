package de.teamplaner.service;

import de.teamplaner.Testdaten;
import de.teamplaner.dto.BenutzerFormDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.BenutzerRepository;
import de.teamplaner.repository.KommentarRepository;
import de.teamplaner.repository.OrganisationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BenutzerServiceTest {

    @Mock private BenutzerRepository benutzerRepository;
    @Mock private OrganisationRepository organisationRepository;
    @Mock private KommentarRepository kommentarRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditService auditService;
    @Mock private SitzungsService sitzungsService;
    @InjectMocks private BenutzerService service;

    private final Benutzer admin = benutzer(1L, "admin", Rolle.ADMIN);
    private final Benutzer mia = benutzer(2L, "mia", Rolle.MANAGER);

    private static Benutzer benutzer(long id, String name, Rolle rolle) {
        return Benutzer.builder().id(id).benutzername(name).anzeigename(name).passwort("alt").rolle(rolle).build();
    }

    @BeforeEach
    void vorbereiten() {
        Testdaten.anmelden("admin");
        for (Benutzer benutzer : new Benutzer[]{admin, mia}) {
            when(benutzerRepository.findById(benutzer.getId())).thenReturn(Optional.of(benutzer));
            when(benutzerRepository.findByBenutzername(benutzer.getBenutzername())).thenReturn(Optional.of(benutzer));
        }
        when(benutzerRepository.save(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(passwordEncoder.encode(anyString())).thenAnswer(aufruf -> "verschlüsselt:" + aufruf.getArgument(0));
        when(passwordEncoder.matches("alt-klar", "alt")).thenReturn(true);
    }

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    private BenutzerFormDTO formular(Benutzer vorlage) {
        BenutzerFormDTO dto = new BenutzerFormDTO();
        dto.setBenutzername(vorlage.getBenutzername());
        dto.setAnzeigename(vorlage.getAnzeigename());
        dto.setRolle(vorlage.getRolle());
        dto.setAktiv(vorlage.isAktiv());
        return dto;
    }

    @Test
    void speichern_neuerBenutzer_verschluesseltPasswortUndKuerztNamen() {
        Organisation organisation = Organisation.builder().id(5L).build();
        when(organisationRepository.findById(5L)).thenReturn(Optional.of(organisation));
        BenutzerFormDTO dto = formular(benutzer(0, " neu ", Rolle.LESER));
        dto.setPasswort("geheim-123");
        dto.setOrganisationId(5L);

        Benutzer gespeichert = service.speichern(dto, null);

        assertThat(gespeichert).extracting(Benutzer::getBenutzername, Benutzer::getAnzeigename, Benutzer::getPasswort, Benutzer::getOrganisation)
                .containsExactly("neu", "neu", "verschlüsselt:geheim-123", organisation);
        verify(sitzungsService, never()).beenden(any());
    }

    @Test
    void speichern_unbekannteOrganisation_wirdNichtGefunden() {
        BenutzerFormDTO dto = formular(mia);
        dto.setOrganisationId(9L);

        assertThatThrownBy(() -> service.speichern(dto, null)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void speichern_nurAnzeigenameGeaendert_laesstPasswortUndSitzungenBestehen() {
        BenutzerFormDTO dto = formular(mia);
        dto.setAnzeigename("Mia Neu");

        service.speichern(dto, mia);

        assertThat(mia.getAnzeigename()).isEqualTo("Mia Neu");
        assertThat(mia.getPasswort()).isEqualTo("alt");
        verify(sitzungsService, never()).beenden(any());
    }

    @Test
    void speichern_rolleStatusOderPasswortGeaendert_beendetSitzungen() {
        BenutzerFormDTO rolle = formular(mia);
        rolle.setRolle(Rolle.LESER);
        service.speichern(rolle, mia);

        BenutzerFormDTO status = formular(mia);
        status.setAktiv(false);
        service.speichern(status, mia);

        BenutzerFormDTO passwort = formular(mia);
        passwort.setPasswort("geheim-123");
        service.speichern(passwort, mia);

        verify(sitzungsService, times(3)).beenden("mia");
        assertThat(mia).extracting(Benutzer::getRolle, Benutzer::isAktiv, Benutzer::getPasswort)
                .containsExactly(Rolle.LESER, false, "verschlüsselt:geheim-123");
    }

    @Test
    void speichern_eigenenAccountEntmachten_wirdAbgelehntUndAendertNichts() {
        BenutzerFormDTO deaktiviert = formular(admin);
        deaktiviert.setAktiv(false);
        BenutzerFormDTO herabgestuft = formular(admin);
        herabgestuft.setRolle(Rolle.LESER);
        herabgestuft.setAnzeigename("geändert");

        assertThatThrownBy(() -> service.speichern(deaktiviert, admin)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.speichern(herabgestuft, admin)).isInstanceOf(IllegalStateException.class);
        assertThat(admin).extracting(Benutzer::getRolle, Benutzer::isAktiv, Benutzer::getAnzeigename)
                .containsExactly(Rolle.ADMIN, true, "admin");
    }

    @Test
    void loeschen_beendetSitzungenUndProtokolliert() {
        service.loeschen(2L);

        verify(benutzerRepository).deleteById(2L);
        verify(auditService).log("Benutzer", 2L, "DELETE");
        verify(sitzungsService).beenden("mia");
    }

    @Test
    void loeschen_eigenerAccountOderVerfasserVonKommentaren_wirdAbgelehnt() {
        when(kommentarRepository.existsByBenutzerId(2L)).thenReturn(true);

        assertThatThrownBy(() -> service.loeschen(1L)).hasMessageContaining("Eigener Account");
        assertThatThrownBy(() -> service.loeschen(2L)).hasMessageContaining("Bitte stattdessen deaktivieren");
        verify(benutzerRepository, never()).deleteById(any());
    }

    @Test
    void passwortSetzen_verschluesseltUndBeendetSitzungen() {
        service.passwortSetzen(2L, "geheim-123");

        assertThat(mia.getPasswort()).isEqualTo("verschlüsselt:geheim-123");
        verify(auditService).log("Benutzer", 2L, "PASSWORT_RESET");
        verify(sitzungsService).beenden("mia");
    }

    @Test
    void eigenesPasswortAendern_falschesBisheriges_aendertNichts() {
        assertThat(service.eigenesPasswortAendern("falsch", "geheim-123")).isFalse();

        assertThat(admin.getPasswort()).isEqualTo("alt");
        verify(sitzungsService, never()).beenden(any());
    }

    @Test
    void eigenesPasswortAendern_richtigesBisheriges_aendertUndMeldetAndereGeraeteAb() {
        assertThat(service.eigenesPasswortAendern("alt-klar", "geheim-123")).isTrue();

        assertThat(admin.getPasswort()).isEqualTo("verschlüsselt:geheim-123");
        verify(auditService).log("Benutzer", 1L, "PASSWORT_AENDERUNG");
        verify(sitzungsService).beenden("admin");
    }

    @Test
    void istBenutzernameVergeben_ignoriertLeerraum() {
        when(benutzerRepository.existsByBenutzername("mia")).thenReturn(true);

        assertThat(service.istBenutzernameVergeben(" mia ")).isTrue();
        assertThat(service.istBenutzernameVergeben("neu")).isFalse();
    }

    @Test
    void dashboardLayout_wirdBeimAngemeldetenBenutzerAbgelegt() {
        assertThat(service.getDashboardLayout()).isNull();

        service.dashboardLayoutSpeichern("[1]");

        assertThat(service.getDashboardLayout()).isEqualTo("[1]");
        assertThat(mia.getDashboardLayout()).isNull();
    }

    @Test
    void mitarbeiterZuordnen_verbindetUndTrenntDasEigeneKonto() {
        Mitarbeiter mitarbeiter = Mitarbeiter.builder().id(7L).build();

        service.mitarbeiterZuordnen(mitarbeiter);
        assertThat(admin.getMitarbeiter()).isSameAs(mitarbeiter);

        service.mitarbeiterZuordnen(null);
        assertThat(admin.getMitarbeiter()).isNull();
    }

    @Test
    void aktuellerBenutzer_ohneKonto_meldetFehler() {
        Testdaten.anmelden("geloescht");

        assertThatThrownBy(service::aktuellerBenutzer).isInstanceOf(IllegalStateException.class);
    }
}
