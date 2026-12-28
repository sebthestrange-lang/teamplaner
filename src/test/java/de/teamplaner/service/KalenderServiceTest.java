package de.teamplaner.service;

import de.teamplaner.dto.KalenderEintragDTO;
import de.teamplaner.dto.KalenderTagDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.ProjektStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KalenderServiceTest {

    private static final YearMonth MAI = YearMonth.of(2026, 5);

    @Mock private ProjektService projektService;
    @Mock private AufgabeService aufgabeService;
    @Mock private TodoService todoService;
    @InjectMocks private KalenderService service;

    @ParameterizedTest(name = "{0}: {1} bis {2}")
    @CsvSource({"2027-02, 2027-02-01, 2027-02-28", "2026-05, 2026-04-27, 2026-05-31", "2026-08, 2026-07-27, 2026-09-06"})
    void monatsraster_fuelltGanzeWochenVonMontagBisSonntag(YearMonth monat, LocalDate erster, LocalDate letzter) {
        List<KalenderTagDTO> tage = service.monatsraster(monat);

        assertThat(tage).hasSize((int) (letzter.toEpochDay() - erster.toEpochDay()) + 1);
        assertThat(tage.get(0).datum()).isEqualTo(erster);
        assertThat(tage.get(tage.size() - 1).datum()).isEqualTo(letzter);
        assertThat(tage.stream().filter(KalenderTagDTO::imMonat)).hasSize(monat.lengthOfMonth());
        assertThat(tage.get(0).wochentag()).isEqualTo("Montag");
    }

    @Test
    void monatsraster_ordnetEintraegeIhremTagZu_projekteVorAufgabenVorTodos() {
        LocalDate von = LocalDate.of(2026, 4, 27);
        LocalDate bis = LocalDate.of(2026, 5, 31);
        LocalDate termin = LocalDate.of(2026, 5, 4);
        when(projektService.faelligZwischen(von, bis)).thenReturn(List.of(
                Projekt.builder().id(1L).name("Projekt").status(ProjektStatus.ABGESCHLOSSEN).faelligAm(termin).build()));
        when(aufgabeService.faelligZwischen(von, bis)).thenReturn(List.of(
                Aufgabe.builder().id(2L).titel("Aufgabe").status(AufgabenStatus.OFFEN).faelligAm(termin).build()));
        when(todoService.faelligZwischen(von, bis)).thenReturn(List.of(
                Todo.builder().id(3L).titel("Todo").faelligAm(termin).build(),
                Todo.builder().id(4L).titel("Am Vormonatstag").faelligAm(von).build()));

        List<KalenderTagDTO> tage = service.monatsraster(MAI);

        assertThat(tage.get(7).datum()).isEqualTo(termin);
        assertThat(tage.get(7).eintraege()).extracting(KalenderEintragDTO::titel).containsExactly("Projekt", "Aufgabe", "Todo");
        assertThat(tage.get(7).eintraege()).extracting(KalenderEintragDTO::erledigt).containsExactly(true, false, false);
        assertThat(tage.get(0).eintraege()).extracting(KalenderEintragDTO::id).containsExactly(4L);
        assertThat(tage.get(1).eintraege()).isEmpty();
    }

    @Test
    void ueberfaellig_nurOffeneEintraegeInDerVergangenheit() {
        LocalDate gestern = LocalDate.now().minusDays(1);

        assertThat(KalenderEintragDTO.von(Todo.builder().faelligAm(gestern).build()).ueberfaellig()).isTrue();
        assertThat(KalenderEintragDTO.von(Todo.builder().faelligAm(gestern).erledigt(true).build()).ueberfaellig()).isFalse();
        assertThat(KalenderEintragDTO.von(Todo.builder().faelligAm(LocalDate.now()).build()).ueberfaellig()).isFalse();
    }
}
