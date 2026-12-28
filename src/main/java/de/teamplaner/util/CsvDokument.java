package de.teamplaner.util;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** CSV-Datei, die ein deutsches Excel ohne Import-Assistent richtig öffnet: Semikolons und UTF-8 mit BOM. */
public final class CsvDokument {

    private static final String BOM = "\uFEFF";
    private static final String TRENNZEICHEN = ";";
    private static final String ZEILENENDE = "\r\n";
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private static final Pattern MASKIERUNG_NOETIG = Pattern.compile("[;\"\r\n]");
    private static final Pattern FORMELANFANG = Pattern.compile("^[=+\\-@\t\r]");
    private static final Pattern ZAHL_ODER_TELEFON = Pattern.compile("[+-][0-9 ()/-]+");

    private final StringBuilder inhalt = new StringBuilder(BOM);

    public CsvDokument(String... spalten) {
        zeile((Object[]) spalten);
    }

    public void zeile(Object... werte) {
        inhalt.append(Arrays.stream(werte).map(CsvDokument::feld).collect(Collectors.joining(TRENNZEICHEN)))
                .append(ZEILENENDE);
    }

    public ResponseEntity<byte[]> alsDownload(String dateiname) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dateiname + "\"")
                .body(inhalt.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String feld(Object wert) {
        if (wert == null) return "";
        if (wert instanceof LocalDateTime zeitpunkt) return zeitpunkt.toLocalDate().toString();
        String text = wert instanceof String eingabe ? ohneFormel(eingabe) : wert.toString();
        return MASKIERUNG_NOETIG.matcher(text).find() ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
    }

    /** Excel würde Texte wie {@code =CMD(...)} beim Öffnen ausführen; ein Apostroph macht sie harmlos. */
    private static String ohneFormel(String text) {
        boolean formel = FORMELANFANG.matcher(text).find() && !ZAHL_ODER_TELEFON.matcher(text).matches();
        return formel ? "'" + text : text;
    }
}
