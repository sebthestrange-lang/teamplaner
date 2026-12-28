package de.teamplaner.service;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.repository.AufgabeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ErinnerungsSchedulerTest {

    @Mock private AufgabeRepository aufgabeRepository;
    @Mock private EmailService emailService;
    @InjectMocks private ErinnerungsScheduler scheduler;

    private Aufgabe aufgabe(String titel, Mitarbeiter mitarbeiter) {
        return Aufgabe.builder().titel(titel).mitarbeiter(mitarbeiter).faelligAm(LocalDate.now()).build();
    }

    @Test
    void sendeTaeglicheErinnerungen_ohneMailserver_fragtNichtsAb() {
        when(emailService.isKonfiguriert()).thenReturn(false);

        scheduler.sendeTagliicheErinnerungen();

        verifyNoInteractions(aufgabeRepository);
    }

    @Test
    void sendeTaeglicheErinnerungen_nurAnErreichbareMitarbeiterMitAktivenBenachrichtigungen() {
        when(emailService.isKonfiguriert()).thenReturn(true);
        when(aufgabeRepository.findAll(ArgumentMatchers.<Specification<Aufgabe>>any())).thenReturn(List.of(
                aufgabe("Bericht", Mitarbeiter.builder().email("mia@example.org").build()),
                aufgabe("Abgewählt", Mitarbeiter.builder().email("leo@example.org").benachrichtigungenAktiv(false).build()),
                aufgabe("Ohne Adresse", Mitarbeiter.builder().email(" ").build()),
                aufgabe("Nicht zugewiesen", null)));

        scheduler.sendeTagliicheErinnerungen();

        verify(emailService).isKonfiguriert();
        verify(emailService).sendeErinnerung("mia@example.org", "Bericht", LocalDate.now());
        verifyNoMoreInteractions(emailService);
    }
}
