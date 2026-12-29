package de.teamplaner.config;

import de.teamplaner.service.Anmeldeschutz;
import de.teamplaner.service.BenutzerDetailsService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final int UNBEGRENZT = -1;

    /** Skripte und Stile nur von hier und vom CDN; eingebettete braucht die Oberfläche noch. */
    private static final String INHALTSREGELN = String.join("; ",
            "default-src 'self'",
            "script-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net/npm/",
            "style-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net/npm/",
            "font-src https://cdn.jsdelivr.net/npm/",
            "img-src 'self' data:",
            "object-src 'none'",
            "base-uri 'none'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, BenutzerDetailsService uds,
                                           SessionRegistry sessionRegistry, Anmeldeschutz anmeldeschutz) throws Exception {
        http
            .userDetailsService(uds)
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/login", "/css/**", "/js/**", "/favicon.svg", "/favicon.ico").permitAll()
                .requestMatchers("/benutzer/**", "/organisationen/**", "/audit/**", "/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/dashboard/layout/**", "/profil/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/**").hasAnyRole("ADMIN", "MANAGER")
                .requestMatchers("/*/neu", "/*/*/bearbeiten").hasAnyRole("ADMIN", "MANAGER")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("benutzername")
                .passwordParameter("passwort")
                .defaultSuccessUrl("/", true)
                // Der Hinweis hängt nicht davon ab, ob es das Konto gibt, sonst ließen sich Benutzernamen ermitteln
                .failureHandler((anfrage, antwort, fehler) -> antwort.sendRedirect(anfrage.getContextPath()
                        + (anmeldeschutz.istGesperrt(anfrage.getParameter("benutzername")) ? "/login?gesperrt" : "/login?error")))
                .permitAll()
            )
            // Sitzungen registrieren, damit SitzungsService sie beim Sperren eines Kontos beenden kann
            .sessionManagement(session -> session
                .maximumSessions(UNBEGRENZT)
                .sessionRegistry(sessionRegistry)
                .expiredUrl("/login?beendet")
            )
            .headers(headers -> headers
                .contentSecurityPolicy(regeln -> regeln.policyDirectives(INHALTSREGELN))
                .referrerPolicy(regel -> regel.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN))
            )
            .logout(logout -> logout
                .logoutSuccessUrl("/login?abgemeldet")
                .permitAll()
            );
        return http.build();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    /** Meldet abgelaufene HTTP-Sitzungen an die SessionRegistry, damit sie dort nicht liegen bleiben. */
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
