package de.teamplaner.repository;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.dto.AufgabenUebersichtDTO;
import de.teamplaner.dto.MitarbeiterAuslastungDTO;
import de.teamplaner.dto.TeamAuslastungDTO;
import de.teamplaner.model.*;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.service.AufgabeService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

@Integrationstest
@Transactional
class AufgabenAbfragenTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Autowired private Testdaten daten;
    @Autowired private AufgabeService service;
    @Autowired private AufgabeRepository aufgaben;
    @Autowired private EntityManager entityManager;

    private Organisation organisation;

    @BeforeEach
    void vorbereiten() {
        Organisation fremde = daten.organisation();
        daten.aufgabe(fremde, a -> a.setFaelligAm(HEUTE));
        daten.aufgabe(fremde, a -> a.setFaelligAm(HEUTE.minusDays(1)));
        organisation = daten.angemeldeteOrganisation();
    }

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    private Aufgabe faellig(LocalDate datum, AufgabenStatus status) {
        return daten.aufgabe(organisation, a -> {
            a.setFaelligAm(datum);
            a.setStatus(status);
        });
    }

    private List<Aufgabe> gefiltert(Consumer<AufgabeFilterDTO> einstellung) {
        AufgabeFilterDTO filter = new AufgabeFilterDTO();
        einstellung.accept(filter);
        return service.mitFilter(filter);
    }

    @Test
    void mitFilter_jedesFeld_liefertNurPassendeAufgaben() {
        Team team = daten.team(organisation);
        Projekt projekt = daten.projekt(organisation, p -> p.setTeam(team));
        Mitarbeiter mitarbeiter = daten.mitarbeiter(organisation, m -> { });
        Tag tag = daten.tag(organisation);
        Aufgabe treffer = daten.aufgabe(organisation, a -> {
            a.setBeschreibung("Straße kehren");
            a.setProjekt(projekt);
            a.setMitarbeiter(mitarbeiter);
            a.setStatus(AufgabenStatus.IN_BEARBEITUNG);
            a.setPrioritaet(Prioritaet.KRITISCH);
            a.setTags(new HashSet<>(Set.of(tag, daten.tag(organisation))));
        });
        Aufgabe andere = daten.aufgabe(organisation, a -> { });

        assertThat(gefiltert(f -> { })).containsExactlyInAnyOrder(treffer, andere);
        assertThat(gefiltert(f -> f.setTeamId(team.getId()))).containsExactly(treffer);
        assertThat(gefiltert(f -> f.setProjektId(projekt.getId()))).containsExactly(treffer);
        assertThat(gefiltert(f -> f.setMitarbeiterId(mitarbeiter.getId()))).containsExactly(treffer);
        assertThat(gefiltert(f -> f.setStatus(AufgabenStatus.IN_BEARBEITUNG))).containsExactly(treffer);
        assertThat(gefiltert(f -> f.setPrioritaet(Prioritaet.KRITISCH))).containsExactly(treffer);
        assertThat(gefiltert(f -> f.setTagId(tag.getId()))).containsExactly(treffer);
        assertThat(gefiltert(f -> f.setSuche("STRASSE"))).isEmpty();
        assertThat(gefiltert(f -> f.setSuche("straße"))).containsExactly(treffer);
        assertThat(gefiltert(f -> {
            f.setSuche(andere.getTitel());
            f.setPrioritaet(Prioritaet.KRITISCH);
        })).isEmpty();
    }

    @Test
    void mitFilter_faelligkeit_beruecksichtigtZeitraumUndAbschluss() {
        Aufgabe ueberfaellig = faellig(HEUTE.minusDays(1), AufgabenStatus.OFFEN);
        faellig(HEUTE.minusDays(1), AufgabenStatus.ABGESCHLOSSEN);
        Aufgabe heute = faellig(HEUTE, AufgabenStatus.OFFEN);
        Aufgabe inEinerWoche = faellig(HEUTE.plusDays(7), AufgabenStatus.OFFEN);
        faellig(HEUTE.plusDays(8), AufgabenStatus.OFFEN);
        faellig(null, AufgabenStatus.OFFEN);

        assertThat(gefiltert(f -> f.setFaelligkeit("ueberfaellig"))).containsExactly(ueberfaellig);
        assertThat(gefiltert(f -> f.setFaelligkeit("heute"))).containsExactly(heute);
        assertThat(gefiltert(f -> f.setFaelligkeit("woche"))).containsExactlyInAnyOrder(heute, inEinerWoche);
        assertThat(gefiltert(f -> f.setFaelligkeit("unbekannt"))).hasSize(6);
    }

    private AufgabenUebersichtDTO uebersicht(Consumer<AufgabeFilterDTO> einstellung) {
        AufgabeFilterDTO filter = new AufgabeFilterDTO();
        einstellung.accept(filter);
        return service.uebersicht(filter);
    }

    private Aufgabe erledigtVorTagen(int tage) {
        return daten.aufgabe(organisation, a -> {
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
            a.setAbgeschlossenAm(HEUTE.minusDays(tage).atStartOfDay());
        });
    }

    @Test
    void uebersicht_zeigtDringendesZuerstUndErledigtesAmEnde() {
        Aufgabe vorgestern = erledigtVorTagen(2);
        Aufgabe gestern = erledigtVorTagen(1);
        Aufgabe ohneTermin = daten.aufgabe(organisation, a -> { });
        Aufgabe heute = faellig(HEUTE, AufgabenStatus.OFFEN);
        Aufgabe heuteWichtig = daten.aufgabe(organisation, a -> { a.setFaelligAm(HEUTE); a.setPrioritaet(Prioritaet.HOCH); });
        Aufgabe ueberfaellig = faellig(HEUTE.minusDays(1), AufgabenStatus.IN_BEARBEITUNG);

        assertThat(uebersicht(f -> { }).aufgaben()).containsExactly(ueberfaellig, heuteWichtig, heute, ohneTermin, gestern, vorgestern);
    }

    @Test
    void uebersicht_verteiltAufgabenAufAlleSpalten() {
        Aufgabe offen = faellig(HEUTE, AufgabenStatus.OFFEN);
        Aufgabe fertig = faellig(HEUTE, AufgabenStatus.ABGESCHLOSSEN);
        faellig(HEUTE.plusDays(30), AufgabenStatus.OFFEN);

        assertThat(uebersicht(f -> f.setFaelligkeit("heute")).spalten()).containsExactly(
                entry(AufgabenStatus.OFFEN, List.of(offen)),
                entry(AufgabenStatus.IN_BEARBEITUNG, List.of()),
                entry(AufgabenStatus.ABGESCHLOSSEN, List.of(fertig)));
    }

    @Test
    void uebersicht_blendetLangeErledigtesAusBisDanachGefragtWird() {
        Aufgabe offen = faellig(HEUTE.minusYears(1), AufgabenStatus.OFFEN);
        Aufgabe geradeNoch = erledigtVorTagen(56);
        Aufgabe langeHer = erledigtVorTagen(57);

        assertThat(uebersicht(f -> { })).isEqualTo(new AufgabenUebersichtDTO(List.of(offen, geradeNoch), 1));
        assertThat(uebersicht(f -> f.setAlle(true))).isEqualTo(new AufgabenUebersichtDTO(List.of(offen, geradeNoch, langeHer), 0));
        assertThat(uebersicht(f -> f.setStatus(AufgabenStatus.ABGESCHLOSSEN))).isEqualTo(new AufgabenUebersichtDTO(List.of(geradeNoch, langeHer), 0));
        assertThat(uebersicht(f -> f.setSuche(langeHer.getTitel()))).isEqualTo(new AufgabenUebersichtDTO(List.of(), 1));
        assertThat(uebersicht(f -> f.setSuche(offen.getTitel()))).isEqualTo(new AufgabenUebersichtDTO(List.of(offen), 0));
        assertThat(gefiltert(f -> { })).as("der Export bleibt vollständig").hasSize(3);
    }

    @Test
    void moeglicheBlocker_sindOffenNochNichtVerknuepftUndErgebenKeinenKreis() {
        Projekt projekt = daten.projekt(organisation, p -> { });
        Aufgabe verknuepft = daten.aufgabe(organisation, a -> a.setProjekt(projekt));
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { a.setProjekt(projekt); a.setBlockiertVon(Set.of(verknuepft)); });
        Aufgabe wartetSchon = daten.aufgabe(organisation, a -> a.setBlockiertVon(Set.of(aufgabe)));
        daten.aufgabe(organisation, a -> a.setBlockiertVon(Set.of(wartetSchon)));
        faellig(HEUTE, AufgabenStatus.ABGESCHLOSSEN);
        Aufgabe imProjekt = daten.aufgabe(organisation, a -> a.setProjekt(projekt));
        Aufgabe z = daten.aufgabe(organisation, a -> a.setTitel("Z"));
        Aufgabe b = daten.aufgabe(organisation, a -> a.setTitel("B"));

        assertThat(service.moeglicheBlocker(aufgabe)).containsOnly(entry(true, List.of(imProjekt)), entry(false, List.of(b, z)));
        assertThat(service.moeglicheBlocker(z).get(true)).as("ohne Projekt").isEmpty();
    }

    @Test
    void suchen_findetTitelUndBeschreibungOhneGrossschreibung() {
        Aufgabe imTitel = daten.aufgabe(organisation, a -> a.setTitel("Server umziehen"));
        Aufgabe inBeschreibung = daten.aufgabe(organisation, a -> a.setBeschreibung("betrifft den SERVER im Keller"));
        daten.aufgabe(organisation, a -> { });

        assertThat(service.suchen("server")).containsExactlyInAnyOrder(imTitel, inBeschreibung);
        assertThat(service.suchen(" ")).isEmpty();
    }

    @Test
    void faelligZwischen_schliesstBeideRandtageEinUndSortiertNachTitel() {
        Aufgabe zuletzt = daten.aufgabe(organisation, a -> { a.setTitel("B"); a.setFaelligAm(HEUTE); });
        Aufgabe zuerst = daten.aufgabe(organisation, a -> { a.setTitel("A"); a.setFaelligAm(HEUTE.plusDays(3)); });
        faellig(HEUTE.minusDays(1), AufgabenStatus.OFFEN);
        faellig(HEUTE.plusDays(4), AufgabenStatus.OFFEN);

        assertThat(service.faelligZwischen(HEUTE, HEUTE.plusDays(3))).containsExactly(zuerst, zuletzt);
    }

    @Test
    void kennzahlen_zaehlenNurDieEigeneOrganisation() {
        Aufgabe heuteOffen = faellig(HEUTE, AufgabenStatus.OFFEN);
        faellig(HEUTE, AufgabenStatus.ABGESCHLOSSEN);
        faellig(HEUTE.minusDays(1), AufgabenStatus.IN_BEARBEITUNG);
        faellig(HEUTE.minusDays(1), AufgabenStatus.ABGESCHLOSSEN);

        assertThat(service.alleAufgaben()).hasSize(4);
        assertThat(service.heuteFaellig()).containsExactly(heuteOffen);
        assertThat(service.anzahlOffen()).isEqualTo(2);
        assertThat(service.anzahlUeberfaellig()).isEqualTo(1);
        assertThat(service.anzahlNachStatus(AufgabenStatus.ABGESCHLOSSEN)).isEqualTo(2);
    }

    @Test
    void auslastungJeMitarbeiter_nenntDieAmStaerkstenBelastetenZuerst() {
        Team team = daten.team(organisation);
        Mitarbeiter eine = daten.mitarbeiter(organisation, m -> m.setNachname("Adam"));
        Mitarbeiter zwei = daten.mitarbeiter(organisation, m -> { m.setNachname("Zander"); m.setTeam(team); });
        Mitarbeiter auchEine = daten.mitarbeiter(organisation, m -> m.setNachname("Berg"));
        Mitarbeiter fertig = daten.mitarbeiter(organisation, m -> { });
        for (Mitarbeiter mitarbeiter : List.of(auchEine, eine, zwei, zwei)) {
            daten.aufgabe(organisation, a -> a.setMitarbeiter(mitarbeiter));
        }
        daten.aufgabe(organisation, a -> { a.setMitarbeiter(fertig); a.setStatus(AufgabenStatus.ABGESCHLOSSEN); });
        daten.aufgabe(organisation, a -> { });

        assertThat(service.auslastungJeMitarbeiter()).containsExactly(new MitarbeiterAuslastungDTO(zwei, 2),
                new MitarbeiterAuslastungDTO(eine, 1), new MitarbeiterAuslastungDTO(auchEine, 1));
    }

    @Test
    void auslastungFuerTeam_zaehltAufgabenDerTeammitglieder() {
        Team team = daten.team(organisation);
        Mitarbeiter mitglied = daten.mitarbeiter(organisation, m -> m.setTeam(team));
        Mitarbeiter ohneTeam = daten.mitarbeiter(organisation, m -> { });
        for (AufgabenStatus status : AufgabenStatus.values()) {
            daten.aufgabe(organisation, a -> { a.setMitarbeiter(mitglied); a.setStatus(status); });
        }
        daten.aufgabe(organisation, a -> a.setMitarbeiter(ohneTeam));

        assertThat(service.auslastungFuerTeam(team)).isEqualTo(new TeamAuslastungDTO(1, 1, 1));
    }

    @Test
    void letzteAktivitaeten_liefertDieNeuestenZuerst() {
        Aufgabe erste = daten.aufgabe(organisation, a -> { });
        Aufgabe zweite = daten.aufgabe(organisation, a -> { });
        Aufgabe dritte = daten.aufgabe(organisation, a -> { });
        entityManager.flush();
        for (Aufgabe aufgabe : List.of(erste, zweite, dritte)) {
            entityManager.createNativeQuery("UPDATE aufgaben SET erstellt_am = DATEADD(MINUTE, ?, erstellt_am) WHERE id = ?")
                    .setParameter(1, aufgabe == zweite ? 10 : 0).setParameter(2, aufgabe.getId()).executeUpdate();
        }

        assertThat(service.letzteAktivitaeten(1)).containsExactly(zweite);
        assertThat(service.letzteAktivitaeten(8)).hasSize(3);
    }

    @Test
    void loeschen_blockierendeAufgabe_gibtAbhaengigeFrei() {
        Aufgabe blocker = daten.aufgabe(organisation, a -> { });
        Aufgabe abhaengige = daten.aufgabe(organisation, a -> a.setBlockiertVon(new HashSet<>(Set.of(blocker))));
        daten.kommentar(blocker, daten.benutzer(Rolle.MANAGER, organisation));
        entityManager.flush();
        entityManager.clear();

        service.loeschen(blocker.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(aufgaben.existsById(blocker.getId())).isFalse();
        assertThat(aufgaben.findById(abhaengige.getId()).orElseThrow().getBlockiertVon()).isEmpty();
    }

    @Test
    void findOffeneBlockiertDurch_nurOffeneAufgabenHinterOffenenDesMitarbeiters() {
        Mitarbeiter ich = daten.mitarbeiter(organisation, m -> { });
        Aufgabe offene = daten.aufgabe(organisation, a -> a.setMitarbeiter(ich));
        Aufgabe zweite = daten.aufgabe(organisation, a -> a.setMitarbeiter(ich));
        Aufgabe erledigte = daten.aufgabe(organisation, a -> {
            a.setMitarbeiter(ich);
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        });
        Aufgabe wartet = daten.aufgabe(organisation, a -> a.setBlockiertVon(Set.of(offene, zweite, erledigte)));
        daten.aufgabe(organisation, a -> a.setBlockiertVon(Set.of(erledigte)));
        daten.aufgabe(organisation, a -> a.setBlockiertVon(Set.of(wartet)));
        daten.aufgabe(organisation, a -> {
            a.setBlockiertVon(Set.of(offene));
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        });

        assertThat(aufgaben.findOffeneBlockiertDurch(ich, AufgabenStatus.ABGESCHLOSSEN)).containsExactly(wartet);
    }

    @Test
    void terminieren_aendertNurDenZeitraum() {
        Aufgabe aufgabe = faellig(HEUTE, AufgabenStatus.IN_BEARBEITUNG);

        service.terminieren(aufgabe.getId(), HEUTE.plusDays(1), HEUTE.plusDays(3));
        assertThat(service.findByIdOrThrow(aufgabe.getId())).extracting(Aufgabe::getBeginnAm, Aufgabe::getFaelligAm, Aufgabe::getStatus)
                .containsExactly(HEUTE.plusDays(1), HEUTE.plusDays(3), AufgabenStatus.IN_BEARBEITUNG);

        service.terminieren(aufgabe.getId(), null, null);
        assertThat(service.findByIdOrThrow(aufgabe.getId())).extracting(Aufgabe::getBeginnAm, Aufgabe::getFaelligAm).containsOnlyNulls();
    }
}
