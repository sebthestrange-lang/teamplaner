package de.teamplaner.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class EmailServiceTest {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailService service = new EmailService();

    private void konfigurieren() {
        ReflectionTestUtils.setField(service, "mailSender", mailSender);
        ReflectionTestUtils.setField(service, "absender", "planer@example.org");
    }

    private SimpleMailMessage gesendet(LocalDate faelligAm) {
        konfigurieren();
        service.sendeErinnerung("mia@example.org", "Bericht", faelligAm);
        ArgumentCaptor<SimpleMailMessage> nachricht = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(nachricht.capture());
        return nachricht.getValue();
    }

    @Test
    void sendeErinnerung_heuteFaellig_nenntTitelUndTermin() {
        SimpleMailMessage nachricht = gesendet(LocalDate.now());

        assertThat(nachricht.getTo()).containsExactly("mia@example.org");
        assertThat(nachricht.getFrom()).isEqualTo("planer@example.org");
        assertThat(nachricht.getSubject()).contains("Bericht");
        assertThat(nachricht.getText()).contains("\"Bericht\" ist heute (" + LocalDate.now().format(DATUM) + ") fällig");
    }

    @Test
    void sendeErinnerung_ueberfaellig_nenntVergangenenTermin() {
        LocalDate gestern = LocalDate.now().minusDays(1);

        assertThat(gesendet(gestern).getText()).contains("war am " + gestern.format(DATUM) + " fällig");
    }

    @Test
    void sendeErinnerung_ohneMailserver_tutNichts() {
        assertThat(service.isKonfiguriert()).isFalse();
        assertThatCode(() -> service.sendeErinnerung("mia@example.org", "Bericht", LocalDate.now())).doesNotThrowAnyException();
    }

    @Test
    void sendeErinnerung_mailserverFehler_brichtNichtAb() {
        konfigurieren();
        doThrow(new MailSendException("nicht erreichbar")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThat(service.isKonfiguriert()).isTrue();
        assertThatCode(() -> service.sendeErinnerung("mia@example.org", "Bericht", LocalDate.now())).doesNotThrowAnyException();
    }
}
