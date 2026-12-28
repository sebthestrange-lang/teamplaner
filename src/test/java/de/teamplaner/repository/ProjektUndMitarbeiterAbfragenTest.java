package de.teamplaner.repository;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.dto.MitarbeiterFilterDTO;
import de.teamplaner.dto.ProjektFilterDTO;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.ProjektStatus;
import de.teamplaner.service.MitarbeiterService;
import de.teamplaner.service.ProjektService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
@Transactional
class ProjektUndMitarbeiterAbfragenTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Autowired private Testdaten daten;
    @Autowired private ProjektService projekte;
    @Autowired private MitarbeiterService mitarbeiter;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private EntityManager entityManager;

    private Organisation organisation;

    @BeforeEach
    void vorbereiten() {
        Organisation fremde = daten.organisation();
        daten.projekt(fremde, p -> p.setFaelligAm(HEUTE));
        daten.mitarbeiter(fremde, m -> { });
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

    private List<Projekt> projekteMit(Consumer<ProjektFilterDTO> einstellung) {
        ProjektFilterDTO filter = new ProjektFilterDTO();
        einstellung.accept(filter);
        return projekte.mitFilter(filter);
    }

    private List<Mitarbeiter> mitarbeiterMit(Consumer<MitarbeiterFilterDTO> einstellung) {
        MitarbeiterFilterDTO filter = new MitarbeiterFilterDTO();
        einstellung.accept(filter);
        return mitarbeiter.mitFilter(filter);
    }

    private Projekt faelligesProjekt(LocalDate datum, ProjektStatus status) {
        return daten.projekt(organisation, p -> { p.setFaelligAm(datum); p.setStatus(status); });
    }

    @Test
    void projektfilter_jedesFeld_liefertNurPassendeProjekte() {
        Team team = daten.team(organisation);
        Projekt treffer = daten.projekt(organisation, p -> {
            p.setTeam(team);
            p.setStatus(ProjektStatus.GEPLANT);
            p.setBeschreibung("Umbau der Küche");
        });
        Projekt anderes = daten.projekt(organisation, p -> { });

        assertThat(projekteMit(f -> { })).containsExactlyInAnyOrder(treffer, anderes);
        assertThat(projekteMit(f -> f.setTeamId(team.getId()))).containsExactly(treffer);
        assertThat(projekteMit(f -> f.setStatus(ProjektStatus.GEPLANT))).containsExactly(treffer);
        assertThat(projekteMit(f -> f.setSuche("KÜCHE"))).containsExactly(treffer);
        assertThat(projekteMit(f -> f.setSuche(anderes.getName()))).containsExactly(anderes);
        assertThat(projekte.findByTeam(team)).containsExactly(treffer);
        assertThat(projekte.suchen("küche")).containsExactly(treffer);
        assertThat(projekte.suchen("")).isEmpty();
        assertThat(projekte.alleProjekte()).hasSize(2);
    }

    @Test
    void projektfilter_faelligkeit_beruecksichtigtZeitraumUndAbschluss() {
        Projekt ueberfaellig = faelligesProjekt(HEUTE.minusDays(1), ProjektStatus.AKTIV);
        faelligesProjekt(HEUTE.minusDays(1), ProjektStatus.ABGESCHLOSSEN);
        Projekt inEinerWoche = faelligesProjekt(HEUTE.plusDays(7), ProjektStatus.AKTIV);
        faelligesProjekt(HEUTE.plusDays(8), ProjektStatus.AKTIV);

        assertThat(projekteMit(f -> f.setFaelligkeit("ueberfaellig"))).containsExactly(ueberfaellig);
        assertThat(projekteMit(f -> f.setFaelligkeit("woche"))).containsExactly(inEinerWoche);
        assertThat(projekte.faelligZwischen(HEUTE, HEUTE.plusDays(7))).containsExactly(inEinerWoche);
    }

    @Test
    void projektstatistik_zaehltJeBeteiligtem() {
        Projekt projekt = daten.projekt(organisation, p -> { });
        Mitarbeiter mia = daten.mitarbeiter(organisation, m -> { });
        daten.aufgabe(organisation, a -> { a.setProjekt(projekt); a.setMitarbeiter(mia); });
        daten.aufgabe(organisation, a -> { a.setProjekt(projekt); a.setMitarbeiter(mia); a.setStatus(AufgabenStatus.ABGESCHLOSSEN); });
        daten.aufgabe(organisation, a -> a.setProjekt(projekt));

        assertThat(projekte.getBeteiligteMitarbeiter(projekt.getId())).containsExactly(mia);
        assertThat(projekte.getAufgabenStatistikJeMitarbeiter(projekt.getId()))
                .isEqualTo(Map.of(mia.getId(), Map.of("offen", 1L, "erledigt", 1L)));
    }

    @Test
    void projektLoeschen_entferntAuchSeineAufgaben() {
        Projekt projekt = daten.projekt(organisation, p -> { });
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setProjekt(projekt));
        neuLaden();

        projekte.loeschen(projekt.getId());
        neuLaden();

        assertThat(aufgaben.existsById(aufgabe.getId())).isFalse();
    }

    @Test
    void mitarbeiterfilter_jedesFeld_liefertNurPassendeMitarbeiter() {
        Team team = daten.team(organisation);
        Mitarbeiter treffer = daten.mitarbeiter(organisation, m -> {
            m.setTeam(team);
            m.setVorname("Jörg");
            m.setRolle("Entwicklung");
            m.setEmail("j.b@example.org");
        });
        Mitarbeiter ohneTeam = daten.mitarbeiter(organisation, m -> { });

        assertThat(mitarbeiterMit(f -> { })).containsExactlyInAnyOrder(treffer, ohneTeam);
        assertThat(mitarbeiterMit(f -> f.setTeamId(team.getId()))).containsExactly(treffer);
        assertThat(mitarbeiterMit(f -> f.setRolle("entwick"))).containsExactly(treffer);
        for (String suche : List.of("JÖRG", treffer.getNachname(), "@example")) {
            assertThat(mitarbeiterMit(f -> f.setSuche(suche))).as(suche).containsExactly(treffer);
            assertThat(mitarbeiter.suchen(suche)).as(suche).containsExactly(treffer);
        }
        assertThat(mitarbeiter.suchen(null)).isEmpty();
        assertThat(mitarbeiter.findByTeam(team)).containsExactly(treffer);
        assertThat(mitarbeiter.findOhneTeam()).containsExactly(ohneTeam);
        assertThat(mitarbeiter.anzahl()).isEqualTo(2);
        assertThat(mitarbeiter.alleMitarbeiter()).hasSize(2);
    }

    @Test
    void mitarbeiterLoeschen_laesstSeineAufgabenStehen() {
        Mitarbeiter mia = daten.mitarbeiter(organisation, m -> { });
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setMitarbeiter(mia));
        neuLaden();

        mitarbeiter.loeschen(mia.getId());
        neuLaden();

        assertThat(aufgaben.findById(aufgabe.getId()).orElseThrow().getMitarbeiter()).isNull();
    }
}
