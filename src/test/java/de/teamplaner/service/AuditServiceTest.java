package de.teamplaner.service;

import de.teamplaner.Testdaten;
import de.teamplaner.model.AuditLog;
import de.teamplaner.repository.AuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuditServiceTest {

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    private final AuditService service = new AuditService(repository);

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    private AuditLog protokolliert() {
        service.log("Team", 3L, "CREATE");
        ArgumentCaptor<AuditLog> eintrag = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(eintrag.capture());
        return eintrag.getValue();
    }

    @Test
    void log_haeltBenutzerEintragUndZeitpunktFest() {
        Testdaten.anmelden("mia");

        AuditLog eintrag = protokolliert();

        assertThat(eintrag).extracting(AuditLog::getEntityType, AuditLog::getEntityId, AuditLog::getAktion, AuditLog::getBenutzername)
                .containsExactly("Team", 3L, "CREATE", "mia");
        assertThat(eintrag.getZeitpunkt()).isNotNull();
    }

    @Test
    void log_ohneAnmeldung_schreibtSystem() {
        assertThat(protokolliert().getBenutzername()).isEqualTo("system");
    }

    @Test
    void log_anonymerAufruf_schreibtSystem() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "schluessel", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThat(protokolliert().getBenutzername()).isEqualTo("system");
    }
}
