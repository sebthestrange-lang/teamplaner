package de.teamplaner.service;

import de.teamplaner.model.Benutzer;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.BenutzerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BenutzerDetailsServiceTest {

    private final BenutzerRepository repository = mock(BenutzerRepository.class);
    private final Anmeldeschutz anmeldeschutz = mock(Anmeldeschutz.class);
    private final BenutzerDetailsService service = new BenutzerDetailsService(repository, anmeldeschutz);

    private void vorhanden(boolean aktiv) {
        when(repository.findByBenutzername("mia")).thenReturn(Optional.of(
                Benutzer.builder().benutzername("mia").passwort("hash").rolle(Rolle.MANAGER).aktiv(aktiv).build()));
    }

    @Test
    void loadUserByUsername_aktiverBenutzer_erhaeltSeineRolle() {
        vorhanden(true);

        UserDetails details = service.loadUserByUsername("mia");

        assertThat(details.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_MANAGER");
        assertThat(details.getPassword()).isEqualTo("hash");
    }

    @Test
    void loadUserByUsername_nachZuVielenFehlversuchen_istGesperrt() {
        vorhanden(true);
        assertThat(service.loadUserByUsername("mia").isAccountNonLocked()).isTrue();

        when(anmeldeschutz.istGesperrt("mia")).thenReturn(true);

        assertThat(service.loadUserByUsername("mia").isAccountNonLocked()).isFalse();
    }

    @Test
    void loadUserByUsername_deaktiviertOderUnbekannt_wirdAbgelehnt() {
        vorhanden(false);

        assertThatThrownBy(() -> service.loadUserByUsername("mia")).isInstanceOf(UsernameNotFoundException.class);
        assertThatThrownBy(() -> service.loadUserByUsername("wer")).isInstanceOf(UsernameNotFoundException.class);
    }
}
