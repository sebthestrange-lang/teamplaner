package de.teamplaner.service;

import de.teamplaner.dto.MeinTagDTO;
import de.teamplaner.dto.MeineAufgabeDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.model.enums.Tagesabschnitt;
import de.teamplaner.repository.AufgabeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeinTagServiceTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Mock private AufgabeRepository aufgabeRepository;
    @Mock private BenutzerService benutzerService;
    @InjectMocks private MeinTagService service;

    private final Mitarbeiter ich = Mitarbeiter.builder().id(1L).vorname("Anna").nachname("Müller").build();
    private long naechsteId = 1;

    private Aufgabe aufgabe(String titel, LocalDate faelligAm) {
        return Aufgabe.builder().id(naechsteId++).titel(titel).faelligAm(faelligAm).mitarbeiter(ich)
                .status(AufgabenStatus.OFFEN).prioritaet(Prioritaet.MITTEL).build();
    }

    private MeinTagDTO meinTag(Aufgabe... aufgaben) {
        when(aufgabeRepository.findByMitarbeiter(ich)).thenReturn(List.of(aufgaben));
        return service.fuer(ich);
    }

    private static List<String> titel(List<Aufgabe> aufgaben) {
        return aufgaben.stream().map(Aufgabe::getTitel).toList();
    }

    @Test
    void fuer_offeneAufgaben_werdenNachFaelligkeitEingeteiltUndLeereAbschnitteWeggelassen() {
        MeinTagDTO tag = meinTag(aufgabe("ohne", null), aufgabe("in 8 Tagen", HEUTE.plusDays(8)), aufgabe("in 7 Tagen", HEUTE.plusDays(7)),
                aufgabe("morgen", HEUTE.plusDays(1)), aufgabe("gestern", HEUTE.minusDays(1)));

        assertThat(tag.abschnitte().entrySet())
                .extracting(abschnitt -> entry(abschnitt.getKey(), titel(abschnitt.getValue().stream().map(MeineAufgabeDTO::aufgabe).toList())))
                .containsExactly(entry(Tagesabschnitt.UEBERFAELLIG, List.of("gestern")),
                        entry(Tagesabschnitt.DEMNAECHST, List.of("morgen", "in 7 Tagen")),
                        entry(Tagesabschnitt.SPAETER, List.of("in 8 Tagen")),
                        entry(Tagesabschnitt.OHNE_TERMIN, List.of("ohne")));
        assertThat(tag.offenHeute()).isEqualTo(1);
    }

    @Test
    void fuer_amSelbenTag_stehtDasWichtigsteVorn() {
        Aufgabe dringend = aufgabe("z dringend", HEUTE);
        dringend.setPrioritaet(Prioritaet.KRITISCH);

        MeinTagDTO tag = meinTag(aufgabe("b", HEUTE), aufgabe("a", HEUTE), dringend);

        assertThat(tag.abschnitte().get(Tagesabschnitt.HEUTE)).extracting(eintrag -> eintrag.aufgabe().getTitel())
                .containsExactly("z dringend", "a", "b");
        assertThat(tag.offenHeute()).isEqualTo(3);
    }

    @Test
    void fuer_erledigteAufgaben_zaehlenNurAmTagDesAbschlusses() {
        Aufgabe heute = aufgabe("heute fertig", HEUTE.minusDays(3));
        heute.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        heute.setAbgeschlossenAm(HEUTE.atTime(0, 0));
        Aufgabe gestern = aufgabe("gestern fertig", HEUTE);
        gestern.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        gestern.setAbgeschlossenAm(HEUTE.atStartOfDay().minusSeconds(1));
        Aufgabe ohneDatum = aufgabe("Altbestand", HEUTE);
        ohneDatum.setStatus(AufgabenStatus.ABGESCHLOSSEN);

        MeinTagDTO tag = meinTag(heute, gestern, ohneDatum);

        assertThat(titel(tag.heuteErledigt())).containsExactly("heute fertig");
        assertThat(tag.abschnitte()).isEmpty();
        assertThat(tag.offenHeute()).isZero();
    }

    @Test
    void fuer_abhaengigkeiten_nenntNurOffeneInBeideRichtungen() {
        Aufgabe erledigt = aufgabe("schon fertig", null);
        erledigt.setStatus(AufgabenStatus.ABGESCHLOSSEN);
        Aufgabe vorher = aufgabe("vorher", null);
        Aufgabe meine = aufgabe("meine", HEUTE);
        meine.setBlockiertVon(Set.of(erledigt, vorher));
        Aufgabe danach = aufgabe("danach", null);
        danach.setBlockiertVon(Set.of(meine));
        when(aufgabeRepository.findOffeneBlockiertDurch(ich, AufgabenStatus.ABGESCHLOSSEN)).thenReturn(List.of(danach));

        MeineAufgabeDTO eintrag = meinTag(meine).abschnitte().get(Tagesabschnitt.HEUTE).get(0);

        assertThat(titel(eintrag.wartetAuf())).containsExactly("vorher");
        assertThat(titel(eintrag.wirdErwartet())).containsExactly("danach");
    }

    @Test
    void anzahlHeuteDran_ohneVerknuepftenMitarbeiter_istNull() {
        when(benutzerService.aktuellerBenutzer()).thenReturn(new Benutzer(),
                Benutzer.builder().mitarbeiter(ich).build());
        when(aufgabeRepository.countByMitarbeiterAndFaelligAmLessThanEqualAndStatusNot(ich, HEUTE, AufgabenStatus.ABGESCHLOSSEN)).thenReturn(4L);

        assertThat(service.anzahlHeuteDran()).isZero();
        assertThat(service.anzahlHeuteDran()).isEqualTo(4);
    }
}
