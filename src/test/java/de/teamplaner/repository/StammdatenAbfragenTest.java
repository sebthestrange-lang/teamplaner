package de.teamplaner.repository;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.service.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
@Transactional
class StammdatenAbfragenTest {

    @Autowired private Testdaten daten;
    @Autowired private TeamService teams;
    @Autowired private TagService tags;
    @Autowired private NotizService notizen;
    @Autowired private KommentarService kommentare;
    @Autowired private OrganisationService organisationen;
    @Autowired private BenutzerService benutzer;
    @Autowired private AuditService audit;
    @Autowired private AuditLogRepository auditLog;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private MitarbeiterRepository mitarbeiter;
    @Autowired private EntityManager entityManager;

    private Organisation organisation;

    @BeforeEach
    void vorbereiten() {
        Organisation fremde = daten.organisation();
        daten.team(fremde);
        daten.tag(fremde);
        organisation = daten.angemeldeteOrganisation();
    }

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    private void neuLaden() {
        entityManager.flush();
        entityManager.clear();
    }

    private Team team(String name) {
        Team team = daten.team(organisation);
        team.setName(name);
        return team;
    }

    @Test
    void teamsUndTags_kommenNachNamenSortiertAusDerEigenenOrganisation() {
        Team zweites = team("B-Team");
        Team erstes = team("A-Team");
        Tag tagB = daten.tag(organisation);
        tagB.setName("b");
        Tag tagA = daten.tag(organisation);
        tagA.setName("a");

        assertThat(teams.alleTeams()).containsExactly(erstes, zweites);
        assertThat(teams.anzahl()).isEqualTo(2);
        assertThat(tags.alleTags()).containsExactly(tagA, tagB);
    }

    @Test
    void teamLoeschen_behaeltMitarbeiterUndEntferntNotizen() {
        Team team = daten.team(organisation);
        Mitarbeiter mitglied = daten.mitarbeiter(organisation, m -> m.setTeam(team));
        Notiz notiz = daten.notiz(team);
        neuLaden();

        teams.loeschen(team.getId());
        neuLaden();

        assertThat(mitarbeiter.findById(mitglied.getId()).orElseThrow().getTeam()).isNull();
        assertThat(entityManager.find(Notiz.class, notiz.getId())).isNull();
    }

    @Test
    void tagLoeschen_entferntIhnNurVonDenAufgaben() {
        Tag tag = daten.tag(organisation);
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setTags(new HashSet<>(Set.of(tag))));
        neuLaden();

        tags.loeschen(tag.getId());
        neuLaden();

        assertThat(aufgaben.findById(aufgabe.getId()).orElseThrow().getTags()).isEmpty();
    }

    @Test
    void notizen_gehoerenZuTeamOderMitarbeiter() {
        Team team = daten.team(organisation);
        Mitarbeiter mia = daten.mitarbeiter(organisation, m -> m.setTeam(team));

        notizen.hinzufuegenFuerTeam("fürs Team", team);
        notizen.hinzufuegenFuerMitarbeiter("für Mia", mia);

        assertThat(notizen.findByTeam(team)).extracting(Notiz::getInhalt).containsExactly("fürs Team");
        assertThat(notizen.findByMitarbeiter(mia)).extracting(Notiz::getInhalt).containsExactly("für Mia");
    }

    @Test
    void kommentare_erscheinenInDerReihenfolgeDesGespraechs() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });
        Benutzer verfasser = benutzer.aktuellerBenutzer();

        kommentare.anlegen(aufgabe, verfasser, " Frage ");
        kommentare.anlegen(aufgabe, verfasser, "Antwort");

        assertThat(kommentare.fuerAufgabe(aufgabe.getId())).extracting(Kommentar::getInhalt).containsExactly("Frage", "Antwort");
    }

    @Test
    void organisationen_kommenNachNamenSortiert() {
        assertThat(organisationen.alle()).contains(organisation).extracting(Organisation::getName).isSorted();
    }

    @Test
    void benutzername_istUnabhaengigVonLeerzeichenVergeben() {
        String name = daten.benutzer(Rolle.LESER, organisation).getBenutzername();

        assertThat(benutzer.istBenutzernameVergeben(" " + name + " ")).isTrue();
        assertThat(benutzer.istBenutzernameVergeben(name + "x")).isFalse();
    }

    @Test
    void audit_zeigtDieNeuestenEintraegeZuerst() {
        audit.log("Test", 1L, "CREATE");
        audit.log("Test", 1L, "DELETE");

        assertThat(auditLog.findTop500ByOrderByZeitpunktDesc()).hasSizeBetween(2, 500)
                .isSortedAccordingTo((a, b) -> b.getZeitpunkt().compareTo(a.getZeitpunkt()))
                .first().extracting(AuditLog::getBenutzername).isEqualTo(benutzer.aktuellerBenutzer().getBenutzername());
    }
}
