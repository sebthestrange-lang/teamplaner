package de.teamplaner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class SitzungsServiceTest {

    private final SessionRegistryImpl registry = new SessionRegistryImpl();
    private final SitzungsService service = new SitzungsService(registry);

    @AfterEach
    void aufraeumen() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void sitzung(String id, String benutzername) {
        registry.registerNewSession(id, User.withUsername(benutzername).password("x").roles("LESER").build());
    }

    private boolean beendet(String id) {
        return registry.getSessionInformation(id).isExpired();
    }

    @Test
    void beenden_trifftNurDenGenanntenBenutzer() {
        sitzung("mia-1", "mia");
        sitzung("mia-2", "mia");
        sitzung("leo-1", "leo");

        service.beenden("mia");

        assertThat(beendet("mia-1")).isTrue();
        assertThat(beendet("mia-2")).isTrue();
        assertThat(beendet("leo-1")).isFalse();
    }

    @Test
    void beenden_verschontDieSitzungDesAufrufs() {
        sitzung("mia-1", "mia");
        sitzung("mia-2", "mia");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(new MockHttpSession(null, "mia-1"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        service.beenden("mia");

        assertThat(beendet("mia-1")).isFalse();
        assertThat(beendet("mia-2")).isTrue();
    }
}
