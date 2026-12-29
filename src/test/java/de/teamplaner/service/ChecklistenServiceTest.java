package de.teamplaner.service;

import de.teamplaner.dto.ChecklistenAenderungDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Checklistenpunkt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChecklistenServiceTest {

    private static final long AUFGABE = 1L;

    @Mock private AufgabeService aufgabeService;
    @InjectMocks private ChecklistenService service;

    private final Aufgabe aufgabe = Aufgabe.builder().id(AUFGABE).titel("Umzug").build();

    /** Drei Punkte A, B und C mit den IDs 10, 11 und 12. */
    @BeforeEach
    void vorbereiten() {
        when(aufgabeService.findByIdOrThrow(AUFGABE)).thenReturn(aufgabe);
        for (String inhalt : new String[]{"A", "B", "C"}) {
            int position = aufgabe.getCheckliste().size();
            aufgabe.getCheckliste().add(Checklistenpunkt.builder().id(10L + position).aufgabe(aufgabe)
                    .inhalt(inhalt).position(position).build());
        }
    }

    /** Inhalte in ihrer Reihenfolge, etwa „ABC“; prüft nebenbei, dass die Positionen lückenlos sind. */
    private String reihenfolge() {
        assertThat(aufgabe.getCheckliste()).extracting(Checklistenpunkt::getPosition)
                .isEqualTo(IntStream.range(0, aufgabe.getCheckliste().size()).boxed().toList());
        return String.join("", aufgabe.getCheckliste().stream().map(Checklistenpunkt::getInhalt).toList());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Kartons kaufen          | Kartons kaufen | false",
            "- Kartons kaufen        | Kartons kaufen | false",
            "• [x] Kartons kaufen    | Kartons kaufen | true",
            "* [ ] Kartons kaufen    | Kartons kaufen | false",
            "[X] Kartons kaufen      | Kartons kaufen | true",
            "[ ] - 5 Grad            | - 5 Grad       | false",
            "-5 Grad                 | -5 Grad        | false",
            "[1] Quelle              | [1] Quelle     | false"})
    void hinzufuegen_erkenntAufzaehlungenUndKaestchen(String zeile, String inhalt, boolean erledigt) {
        service.hinzufuegen(AUFGABE, zeile, null);

        assertThat(aufgabe.getCheckliste()).last().extracting(Checklistenpunkt::getInhalt, Checklistenpunkt::isErledigt)
                .containsExactly(inhalt, erledigt);
    }

    @Test
    void hinzufuegen_mehrereZeilen_ueberspringtLeere() {
        service.hinzufuegen(AUFGABE, "D\r\n\r\n  \n- \n- [ ]\n  E  ", null);

        assertThat(reihenfolge()).isEqualTo("ABCDE");
    }

    @ParameterizedTest
    @CsvSource({"0, XABC", "1, AXBC", "3, ABCX", "99, ABCX", "-1, XABC"})
    void hinzufuegen_anEinerStelle(int stelle, String erwartet) {
        service.hinzufuegen(AUFGABE, "X", stelle);

        assertThat(reihenfolge()).isEqualTo(erwartet);
    }

    @ParameterizedTest
    @CsvSource({"10, 2, BCA", "12, 0, CAB", "11, 1, ABC", "10, 99, BCA", "12, -5, CAB"})
    void aendern_stelle_verschiebt(long punkt, int stelle, String erwartet) {
        service.aendern(AUFGABE, punkt, new ChecklistenAenderungDTO(null, null, stelle));

        assertThat(reihenfolge()).isEqualTo(erwartet);
    }

    @Test
    void aendern_laesstAllesUnberuehrtWasNichtMitkommt() {
        service.aendern(AUFGABE, 11L, new ChecklistenAenderungDTO(null, true, null));
        service.aendern(AUFGABE, 11L, new ChecklistenAenderungDTO("  Neuer\n Text ", null, null));
        service.aendern(AUFGABE, 10L, new ChecklistenAenderungDTO("  ", null, null));

        assertThat(aufgabe.getCheckliste()).extracting(Checklistenpunkt::getInhalt, Checklistenpunkt::isErledigt)
                .containsExactly(tuple("A", false), tuple("Neuer Text", true), tuple("C", false));
        assertThat(aufgabe.checklisteErledigt()).isEqualTo(1);
    }

    @Test
    void loeschen_schliesstDieLuecke() {
        service.loeschen(AUFGABE, 11L);

        assertThat(reihenfolge()).isEqualTo("AC");
    }

    @Test
    void unbekannterPunkt_wirdNichtGefunden() {
        assertThatThrownBy(() -> service.loeschen(AUFGABE, 99L)).isInstanceOf(EntityNotFoundException.class);
        assertThat(reihenfolge()).isEqualTo("ABC");
    }
}
