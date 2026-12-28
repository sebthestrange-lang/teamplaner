package de.teamplaner.dto;

import de.teamplaner.dto.ZeitplanDTO.Abschnitt;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Vier Wochen über den Jahreswechsel, weil dort Monate und Kalenderwochen nicht zusammenpassen. */
class ZeitplanDTOTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 12, 21);

    private final ZeitplanDTO plan = new ZeitplanDTO(MONTAG, LocalDate.of(2027, 1, 17), List.of(), List.of());

    @Test
    void achse_beschriftetMonateNurSoweitSieSichtbarSind() {
        assertThat(plan.monate()).containsExactly(new Abschnitt("Dezember 2026", 0, 11), new Abschnitt("Januar 2027", 11, 17));
    }

    @Test
    void achse_zaehltKalenderwochenNachDeutscherRegel() {
        assertThat(plan.wochen()).containsExactly(new Abschnitt("KW 52", 0, 7), new Abschnitt("KW 53", 7, 7),
                new Abschnitt("KW 1", 14, 7), new Abschnitt("KW 2", 21, 7));
        assertThat(plan.tage()).isEqualTo(28);
        assertThat(plan.einzelneTage()).hasSize(28).startsWith(MONTAG).endsWith(LocalDate.of(2027, 1, 17));
    }

    @Test
    void position_rueckt_wasAusserhalbLiegtAnDenRand() {
        assertThat(plan.position(MONTAG.plusDays(3))).isEqualTo(3);
        assertThat(plan.position(MONTAG.minusYears(1))).isZero();
        assertThat(plan.position(MONTAG.plusYears(1))).isEqualTo(27);

        assertThat(plan.laenge(MONTAG.plusDays(3), MONTAG.plusDays(3))).isEqualTo(1);
        assertThat(plan.laenge(MONTAG.minusDays(5), MONTAG.plusDays(1))).isEqualTo(2);
    }

    @Test
    void zeigt_nurTageDerAchse() {
        assertThat(plan.zeigt(MONTAG)).isTrue();
        assertThat(plan.zeigt(MONTAG.minusDays(1))).isFalse();
        assertThat(plan.zeigt(MONTAG.plusDays(27))).isTrue();
        assertThat(plan.zeigt(MONTAG.plusDays(28))).isFalse();
    }
}
