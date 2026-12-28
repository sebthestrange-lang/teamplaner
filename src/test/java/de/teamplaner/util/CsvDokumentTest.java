package de.teamplaner.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CsvDokumentTest {

    private final CsvDokument csv = new CsvDokument("Titel", "Wert");

    @Test
    void alsDownload_liefertUtf8MitBomUndSemikolons() {
        csv.zeile("Ärger", 5);

        ResponseEntity<byte[]> antwort = csv.alsDownload("test.csv");

        assertThat(new String(antwort.getBody(), StandardCharsets.UTF_8)).isEqualTo("\uFEFFTitel;Wert\r\nÄrger;5\r\n");
        assertThat(antwort.getHeaders().getContentType()).hasToString("text/csv;charset=UTF-8");
        assertThat(antwort.getHeaders().getContentDisposition().getFilename()).isEqualTo("test.csv");
    }

    @Test
    void zeile_maskiertTrennzeichenAnfuehrungszeichenUndUmbrueche() {
        csv.zeile("a;b", "sagt \"ja\"\nund geht");

        assertThat(zweiteZeile()).isEqualTo("\"a;b\";\"sagt \"\"ja\"\"\nund geht\"");
    }

    @Test
    void zeile_schreibtFehlendeWerteLeerUndZeitpunkteAlsDatum() {
        csv.zeile(null, LocalDateTime.of(2026, 5, 4, 13, 30));
        assertThat(zweiteZeile()).isEqualTo(";2026-05-04");

        assertThat(feld(LocalDate.of(2026, 5, 4))).isEqualTo("2026-05-04");
    }

    @ParameterizedTest
    @ValueSource(strings = {"=1+1", "@SUM(A1)", "+cmd|' /C calc'!A0", "-2+3"})
    void zeile_entschaerftFormeln(String eingabe) {
        assertThat(feld(eingabe)).isEqualTo("'" + eingabe);
    }

    @ParameterizedTest
    @CsvSource({"+49 30 1234-56", "-12", "Text = kein Problem"})
    void zeile_laesstHarmloseTexteUnveraendert(String eingabe) {
        assertThat(feld(eingabe)).isEqualTo(eingabe);
    }

    private String feld(Object wert) {
        CsvDokument einzeln = new CsvDokument("Spalte");
        einzeln.zeile(wert);
        return new String(einzeln.alsDownload("x.csv").getBody(), StandardCharsets.UTF_8).split("\r\n")[1];
    }

    private String zweiteZeile() {
        return new String(csv.alsDownload("x.csv").getBody(), StandardCharsets.UTF_8).split("\r\n")[1];
    }
}
