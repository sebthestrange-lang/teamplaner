package de.teamplaner.service;

import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.dto.ZeitplanBalkenDTO;
import de.teamplaner.dto.ZeitplanDTO;
import de.teamplaner.dto.ZeitplanGruppeDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.enums.AufgabenStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ZeitplanServiceTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Mock private AufgabeService aufgabeService;
    @InjectMocks private ZeitplanService service;

    private long naechsteId = 1;

    /** Vor zehn Tagen angelegt; beginn und faellig sind Tage ab heute, null heißt nicht festgelegt. */
    private Aufgabe aufgabe(String titel, Integer beginn, Integer faellig) {
        return Aufgabe.builder().id(naechsteId++).titel(titel).status(AufgabenStatus.OFFEN)
                .erstelltAm(HEUTE.minusDays(10).atTime(9, 0))
                .beginnAm(beginn == null ? null : HEUTE.plusDays(beginn))
                .faelligAm(faellig == null ? null : HEUTE.plusDays(faellig)).build();
    }

    private Aufgabe erledigt(String titel, int abgeschlossen) {
        Aufgabe aufgabe = aufgabe(titel, null, 0);
        aufgabe.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        aufgabe.setAbgeschlossenAm(HEUTE.plusDays(abgeschlossen).atTime(23, 59));
        return aufgabe;
    }

    private Projekt projekt(String name, Integer faellig) {
        return Projekt.builder().id(naechsteId++).name(name).faelligAm(faellig == null ? null : HEUTE.plusDays(faellig)).build();
    }

    private static Aufgabe in(Projekt projekt, Aufgabe aufgabe) {
        aufgabe.setProjekt(projekt);
        return aufgabe;
    }

    private ZeitplanDTO plan(Aufgabe... gefiltert) {
        AufgabeFilterDTO filter = new AufgabeFilterDTO();
        when(aufgabeService.mitFilter(filter)).thenReturn(Arrays.asList(gefiltert));
        return service.erstellen(filter);
    }

    private static List<ZeitplanBalkenDTO> balken(ZeitplanDTO plan) {
        return plan.gruppen().stream().flatMap(gruppe -> gruppe.balken().stream()).toList();
    }

    @Test
    void balken_ohneBeginn_startenAmTagDesAnlegensSpaetestensAberMitDerFaelligkeit() {
        ZeitplanDTO plan = plan(aufgabe("festgelegt", 2, 5), aufgabe("offen", null, 5), aufgabe("nachgetragen", null, -12));

        assertThat(balken(plan)).extracting(b -> b.aufgabe().getTitel(), ZeitplanBalkenDTO::von, ZeitplanBalkenDTO::bis, ZeitplanBalkenDTO::dauer)
                .containsExactly(tuple("nachgetragen", HEUTE.minusDays(12), HEUTE.minusDays(12), 1L),
                        tuple("offen", HEUTE.minusDays(10), HEUTE.plusDays(5), 16L),
                        tuple("festgelegt", HEUTE.plusDays(2), HEUTE.plusDays(5), 4L));
        assertThat(balken(plan)).extracting(ZeitplanBalkenDTO::ueberfaellig).containsExactly(true, false, false);
    }

    @Test
    void erledigtes_endetMitDemAbschlussUndVerschwindetNachAchtWochen() {
        ZeitplanDTO plan = plan(erledigt("neulich", -3), erledigt("gerade noch", -56), erledigt("lange her", -57));

        assertThat(balken(plan)).extracting(b -> b.aufgabe().getTitel(), ZeitplanBalkenDTO::bis, ZeitplanBalkenDTO::ueberfaellig)
                .containsExactly(tuple("gerade noch", HEUTE.minusDays(56), false), tuple("neulich", HEUTE.minusDays(3), false));
    }

    @Test
    void offeneOhneFaelligkeit_stehenAlphabetischNebenDemPlan() {
        Aufgabe fertig = aufgabe("fertig ohne Datum", null, null);
        fertig.setStatus(AufgabenStatus.ABGESCHLOSSEN);

        ZeitplanDTO plan = plan(aufgabe("b", null, null), fertig, aufgabe("a", 3, null));

        assertThat(plan.gruppen()).isEmpty();
        assertThat(plan.ohneTermin()).extracting(Aufgabe::getTitel).containsExactly("a", "b");
    }

    @Test
    void gruppen_folgenDemErstenBalkenUndAufgabenOhneProjektKommenZuletzt() {
        Projekt spaeter = projekt("später", null);
        Projekt frueher = projekt("früher", null);
        Aufgabe ausgeblendet = in(frueher, erledigt("vom Filter ausgeblendet", -1));
        Aufgabe ersteVonFrueher = in(frueher, aufgabe("1", 1, 2));
        when(aufgabeService.alleAufgaben()).thenReturn(List.of(ausgeblendet, ersteVonFrueher));

        ZeitplanDTO plan = plan(aufgabe("lose", 0, 9), in(spaeter, aufgabe("2", 3, 4)), ersteVonFrueher);

        assertThat(plan.gruppen()).extracting(ZeitplanGruppeDTO::projekt).containsExactly(frueher, spaeter, null);
        assertThat(plan.gruppen().get(0)).extracting(ZeitplanGruppeDTO::erledigt, ZeitplanGruppeDTO::gesamt, ZeitplanGruppeDTO::fortschritt)
                .containsExactly(1L, 2L, 50L);
        assertThat(plan.gruppen().get(2).fortschritt()).isZero();
    }

    @Test
    void projekt_dessenAufgabenLaengerDauern_nenntDieTageUeberDerFrist() {
        Projekt projekt = projekt("knapp", 5);

        assertThat(plan(in(projekt, aufgabe("a", 0, 8)), in(projekt, aufgabe("b", 1, 2))).gruppen().get(0))
                .extracting(ZeitplanGruppeDTO::von, ZeitplanGruppeDTO::bis, ZeitplanGruppeDTO::tageUeberFrist)
                .containsExactly(HEUTE, HEUTE.plusDays(8), 3L);
        assertThat(plan(in(projekt, aufgabe("rechtzeitig", 0, 5))).gruppen().get(0).tageUeberFrist()).isZero();
    }

    @Test
    void achse_reichtVonMontagBisSonntagUndSchliesstAlleBalkenEin() {
        ZeitplanDTO leer = plan();
        assertThat(leer.beginn().getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(leer.ende().getDayOfWeek()).isEqualTo(DayOfWeek.SUNDAY);
        assertThat(leer.beginn()).isBetween(HEUTE.minusDays(13), HEUTE.minusDays(7));
        assertThat(leer.ende()).isBetween(HEUTE.plusWeeks(26), HEUTE.plusWeeks(27));

        ZeitplanDTO lang = plan(aufgabe("lang", -90, 300));
        assertThat(lang.beginn()).isBetween(HEUTE.minusDays(96), HEUTE.minusDays(90));
        assertThat(lang.ende()).isBetween(HEUTE.plusDays(328), HEUTE.plusDays(334));
    }

    @Test
    void achse_waechstBeiVertipptenJahreszahlenNichtInsUnendliche() {
        ZeitplanDTO plan = plan(aufgabe("Jahr vertippt", -40_000, 70_000));

        assertThat(plan.beginn()).isAfter(HEUTE.minusYears(1).minusWeeks(1));
        assertThat(plan.ende()).isBefore(HEUTE.plusYears(2).plusWeeks(1));
        ZeitplanBalkenDTO balken = balken(plan).get(0);
        assertThat(plan.position(balken.von())).isZero();
        assertThat(plan.laenge(balken.von(), balken.bis())).isEqualTo(plan.tage());
    }

    @Test
    void konflikt_entstehtWennEineAufgabeVorDemEndeIhresBlockersBeginnt() {
        Aufgabe blocker = aufgabe("Blocker", 0, 5);
        Aufgabe amSelbenTag = wartend(blocker, 5, 9);
        Aufgabe einenTagZuFrueh = wartend(blocker, 4, 9);
        Aufgabe ohneBeginnAberSpaetGenug = wartend(blocker, null, 5);
        Aufgabe ohneBeginnUndZuFrueh = wartend(blocker, null, 4);

        assertThat(balken(plan(amSelbenTag, einenTagZuFrueh, ohneBeginnAberSpaetGenug, ohneBeginnUndZuFrueh)))
                .filteredOn(balken -> !balken.konflikte().isEmpty())
                .allSatisfy(balken -> assertThat(balken.konflikte()).containsExactly(blocker))
                .extracting(ZeitplanBalkenDTO::aufgabe).containsExactlyInAnyOrder(einenTagZuFrueh, ohneBeginnUndZuFrueh);
    }

    @Test
    void konflikt_ueberfaelligeBlockerWerdenFruehestensHeuteFertig() {
        Aufgabe blocker = aufgabe("überfällig", -9, -4);

        assertThat(balken(plan(wartend(blocker, -1, 3))).get(0).konflikte()).containsExactly(blocker);
        assertThat(balken(plan(wartend(blocker, 0, 3))).get(0).konflikte()).isEmpty();
    }

    @Test
    void konflikt_entfaelltFuerErledigtesUndFuerBlockerOhneTermin() {
        Aufgabe erledigteWartende = erledigt("schon fertig", 0);
        erledigteWartende.setBlockiertVon(Set.of(aufgabe("Blocker", 0, 5)));

        assertThat(balken(plan(erledigteWartende, wartend(erledigt("fertig", 0), -5, 5), wartend(aufgabe("ohne Termin", 3, null), -5, 5))))
                .hasSize(3).allSatisfy(balken -> assertThat(balken.konflikte()).isEmpty());
    }

    private Aufgabe wartend(Aufgabe blocker, Integer beginn, Integer faellig) {
        Aufgabe aufgabe = aufgabe("wartet auf " + blocker.getTitel(), beginn, faellig);
        aufgabe.setBlockiertVon(Set.of(blocker));
        return aufgabe;
    }
}
