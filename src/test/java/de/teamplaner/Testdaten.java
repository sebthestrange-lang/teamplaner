package de.teamplaner;

import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.model.enums.ProjektStatus;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Legt Einträge direkt in der Datenbank an – jeder Aufruf mit eindeutigem Namen, damit sich Tests nicht stören. */
@TestComponent
@RequiredArgsConstructor
public class Testdaten {

    public static final String PASSWORT = "geheim-123";

    private static final AtomicInteger NUMMER = new AtomicInteger();

    private final OrganisationRepository organisationen;
    private final BenutzerRepository benutzer;
    private final TeamRepository teams;
    private final MitarbeiterRepository mitarbeiter;
    private final ProjektRepository projekte;
    private final AufgabeRepository aufgaben;
    private final TodoRepository todos;
    private final TagRepository tags;
    private final NotizRepository notizen;
    private final KommentarRepository kommentare;
    private final PasswordEncoder passwordEncoder;

    /** Ein Hash für alle – BCrypt ist absichtlich langsam. */
    private String passwortHash;

    public static String name(String praefix) {
        return praefix + "-" + NUMMER.incrementAndGet() + "-";
    }

    /** Meldet einen Benutzer für direkte Service-Aufrufe im Test-Thread an. */
    public static void anmelden(String benutzername) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(benutzername, null, AuthorityUtils.NO_AUTHORITIES));
    }

    public Organisation organisation() {
        return organisationen.save(Organisation.builder().name(name("Organisation")).build());
    }

    /** Neue Organisation, als deren Manager der Test-Thread angemeldet ist. */
    public Organisation angemeldeteOrganisation() {
        Organisation organisation = organisation();
        anmelden(benutzer(Rolle.MANAGER, organisation).getBenutzername());
        return organisation;
    }

    public Benutzer benutzer(Rolle rolle, Organisation organisation) {
        String name = name(rolle.name().toLowerCase());
        if (passwortHash == null) passwortHash = passwordEncoder.encode(PASSWORT);
        return benutzer.save(Benutzer.builder().benutzername(name).anzeigename("Anzeige " + name)
                .passwort(passwortHash).rolle(rolle).organisation(organisation).build());
    }

    public Team team(Organisation organisation) {
        return teams.save(Team.builder().name(name("Team")).organisation(organisation).build());
    }

    public Tag tag(Organisation organisation) {
        return tags.save(Tag.builder().name(name("Tag")).organisation(organisation).build());
    }

    public Mitarbeiter mitarbeiter(Organisation organisation, Consumer<Mitarbeiter> anpassung) {
        Mitarbeiter neu = Mitarbeiter.builder().vorname("Mia").nachname(name("Muster")).organisation(organisation).build();
        anpassung.accept(neu);
        return mitarbeiter.save(neu);
    }

    public Projekt projekt(Organisation organisation, Consumer<Projekt> anpassung) {
        Projekt neu = Projekt.builder().name(name("Projekt")).status(ProjektStatus.AKTIV).organisation(organisation).build();
        anpassung.accept(neu);
        return projekte.save(neu);
    }

    public Aufgabe aufgabe(Organisation organisation, Consumer<Aufgabe> anpassung) {
        Aufgabe neu = Aufgabe.builder().titel(name("Aufgabe")).status(AufgabenStatus.OFFEN)
                .prioritaet(Prioritaet.MITTEL).organisation(organisation).build();
        anpassung.accept(neu);
        return aufgaben.save(neu);
    }

    public Todo todo(Organisation organisation, Consumer<Todo> anpassung) {
        Todo neu = Todo.builder().titel(name("Todo")).organisation(organisation).build();
        anpassung.accept(neu);
        return todos.save(neu);
    }

    public Notiz notiz(Team team) {
        return notizen.save(Notiz.builder().inhalt(name("Notiz")).team(team).organisation(team.getOrganisation()).build());
    }

    public Kommentar kommentar(Aufgabe aufgabe, Benutzer verfasser) {
        return kommentare.save(Kommentar.builder().inhalt(name("Kommentar")).aufgabe(aufgabe).benutzer(verfasser)
                .organisation(aufgabe.getOrganisation()).build());
    }
}
