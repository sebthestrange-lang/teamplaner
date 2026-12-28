package de.teamplaner.util;

import de.teamplaner.model.enums.TodoWiederholung;
import de.teamplaner.util.Terminerkennung.Fund;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TerminerkennungTest {

    private static final LocalDate MONTAG = LocalDate.of(2026, 12, 28);

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            Angebot schreiben heute              | Angebot schreiben     | 2026-12-28
            Angebot schreiben morgen             | Angebot schreiben     | 2026-12-29
            Angebot schreiben, übermorgen        | Angebot schreiben     | 2026-12-30
            uebermorgen Angebot schreiben        | Angebot schreiben     | 2026-12-30
            Morgen: Müller anrufen               | Müller anrufen        | 2026-12-29
            Bericht Freitag                      | Bericht               | 2027-01-01
            Bericht am freitag                   | Bericht               | 2027-01-01
            Bericht bis spätestens Freitag       | Bericht               | 2027-01-01
            Bericht nächsten Montag              | Bericht               | 2027-01-04
            Bericht Montag                       | Bericht               | 2027-01-04
            Bericht bis Freitag abgeben          | Bericht abgeben       | 2027-01-01
            Bericht nächste Woche                | Bericht               | 2027-01-04
            Bericht nächste Woche Mittwoch       | Bericht               | 2027-01-06
            Bericht nächsten Monat               | Bericht               | 2027-01-01
            Rechnungen prüfen bis Monatsende     | Rechnungen prüfen     | 2026-12-31
            Nachfassen in 3 Tagen                | Nachfassen            | 2026-12-31
            Nachfassen in einer Woche            | Nachfassen            | 2027-01-04
            in 2 Monaten Nachfassen              | Nachfassen            | 2027-02-28
            Steuer bis zum 15.1.                 | Steuer                | 2027-01-15
            Steuer 30.12.                        | Steuer                | 2026-12-30
            Steuer 15.01.27                      | Steuer                | 2027-01-15
            Steuer am 15.1.2028                  | Steuer                | 2028-01-15
            Steuer 15. Januar                    | Steuer                | 2027-01-15
            Steuer 3. März 2028                  | Steuer                | 2028-03-03
            Steuer 2027-02-01                    | Steuer                | 2027-02-01
            15.1. 27 Stühle bestellen            | 27 Stühle bestellen   | 2027-01-15
            Arzttermin morgen um 10 Uhr          | Arzttermin um 10 Uhr  | 2026-12-29
            Arzttermin am Freitag 9:30           | Arzttermin 9:30       | 2027-01-01
            Anruf morgen Nachmittag              | Anruf Nachmittag      | 2026-12-29
            """)
    void einmalig_erkenntTerminUndEntferntIhnAusDemText(String text, String titel, LocalDate datum) {
        assertThat(Terminerkennung.einmalig(text, MONTAG)).isEqualTo(new Fund(titel, datum, TodoWiederholung.KEINE));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Plan für morgen", "Protokoll von Montag", "Protokoll vom 15.1.", "Zugang ab Montag", "Newsletter Guten Morgen",
            "Blumen gießen jeden Montag", "Öffnungszeiten von Montag bis Freitag", "Öffnungszeiten Montag bis Freitag prüfen",
            "Schulung Montag und Dienstag", "Montag und Dienstag Schulung", "Freitag der 13.", "Heute ist Markttag",
            "Urlaub 1.3. bis 15.3. eintragen", "Meeting morgen vorbereiten", "Freitagsrunde planen", "Morgenrunde", "morgen",
            "Release 3.1 bauen", "Rechnung 15.01.2024", "Unmöglich 31.2.", "Unmöglich 29.2.2027", "Kapitel 14.13."})
    void einmalig_laesstTageStehenDieZumInhaltGehoeren(String text) {
        assertThat(Terminerkennung.einmalig(text, MONTAG)).isEqualTo(new Fund(text, null, TodoWiederholung.KEINE));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            Blumen gießen jeden Montag           | Blumen gießen         | 2026-12-28 | WOECHENTLICH
            Jeden Freitag Bericht senden         | Bericht senden        | 2027-01-01 | WOECHENTLICH
            Backup täglich prüfen                | Backup prüfen         | 2026-12-28 | TAEGLICH
            Backup prüfen jeden Tag              | Backup prüfen         | 2026-12-28 | TAEGLICH
            Team-Runde jede Woche                | Team-Runde            | 2026-12-28 | WOECHENTLICH
            Miete monatlich 1.1.                 | Miete                 | 2027-01-01 | MONATLICH
            Milch kaufen morgen                  | Milch kaufen          | 2026-12-29 | KEINE
            Tägliche Zahlen ansehen              | Tägliche Zahlen ansehen |          | KEINE
            """)
    void auchWiederkehrend_erkenntWiederholungen(String text, String titel, LocalDate datum, TodoWiederholung wiederholung) {
        assertThat(Terminerkennung.auchWiederkehrend(text, MONTAG)).isEqualTo(new Fund(titel, datum, wiederholung));
    }

    @Test
    void einmalig_schalttagOhneJahr_faelltInNormalenJahrenAufDen28() {
        assertThat(Terminerkennung.einmalig("Feier 29.2.", MONTAG).datum()).isEqualTo(LocalDate.of(2027, 2, 28));
    }
}
