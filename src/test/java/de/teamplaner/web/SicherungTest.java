package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.web.Testbrowser.Antwort;
import org.h2.tools.RunScript;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class SicherungTest {

    @Value("${local.server.port}") private int port;
    @Value("${teamplaner.backup-verzeichnis}") private Path ablage;
    @Autowired private Testdaten daten;
    @Autowired private JdbcTemplate original;

    private Organisation organisation;
    private Testbrowser admin;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        admin = Testbrowser.angemeldet(port, daten.benutzer(Rolle.ADMIN, organisation));
    }

    private static void einspielen(Connection ziel, String skript) throws SQLException {
        RunScript.execute(ziel, new StringReader(skript));
    }

    private static List<String> zeilenJeTabelle(JdbcTemplate datenbank) {
        return datenbank.queryForList("""
                SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES
                WHERE TABLE_SCHEMA = 'PUBLIC' ORDER BY TABLE_NAME""", String.class).stream()
                .map(tabelle -> tabelle + "=" + datenbank.queryForObject("SELECT COUNT(*) FROM \"" + tabelle + "\"", Long.class))
                .toList();
    }

    @Test
    void sicherung_laesstSichInLeereUndInVorhandeneDatenbankEinspielen() throws SQLException {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> a.setBeschreibung("Grüße; mit 'Anführung'\nund Umbruch"));

        Antwort antwort = admin.sende("/admin/backup/create");

        assertThat(antwort.status()).isEqualTo(200);
        assertThat(antwort.kopf().firstValue("Content-Disposition").orElseThrow())
                .matches("attachment; filename=\"backup_\\d{8}_\\d{6}\\.sql\"");
        JdbcTemplate kopie = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:kopie;DB_CLOSE_DELAY=-1", "sa", ""));
        try (Connection verbindung = kopie.getDataSource().getConnection()) {
            einspielen(verbindung, antwort.text());
            einspielen(verbindung, antwort.text());
        }
        assertThat(kopie.queryForObject("SELECT beschreibung FROM aufgaben WHERE id = ?", String.class, aufgabe.getId()))
                .isEqualTo(aufgabe.getBeschreibung());
        assertThat(zeilenJeTabelle(kopie)).hasSizeGreaterThan(12)
                .filteredOn(zeile -> !zeile.startsWith("AUDIT_LOG")) // der Eintrag über die Sicherung folgt erst danach
                .isSubsetOf(zeilenJeTabelle(original));
    }

    @Test
    void hochladen_mitPfadImDateinamen_bleibtInDerAblage() throws IOException {
        String inhalt = "-- " + Testdaten.name("Sicherung");

        assertThat(admin.ladeHoch("/admin/backup/restore", "../../ausbruch.sql", inhalt).ziel()).isEqualTo("/admin/backup");

        assertThat(admin.hole("/admin/backup").text()).contains("Noch nicht wiederhergestellt", "org.h2.tools.RunScript");
        try (Stream<Path> dateien = Files.list(ablage)) {
            assertThat(dateien.filter(datei -> datei.getFileName().toString().startsWith("restore_")))
                    .anySatisfy(datei -> assertThat(datei).content().isEqualTo(inhalt));
        }
        assertThat(ablage.resolve("../../ausbruch.sql")).doesNotExist();
    }

    @Test
    void hochladen_ohneOderMitFalscherDatei_nenntDenGrund() {
        String meldung = "Bitte eine Sicherungsdatei mit der Endung .sql auswählen.";

        admin.ladeHoch("/admin/backup/restore", "urlaub.jpg", "Bild");
        assertThat(admin.hole("/admin/backup").text()).contains(meldung).doesNotContain("Noch nicht wiederhergestellt");
        admin.ladeHoch("/admin/backup/restore", "leer.sql", "");
        assertThat(admin.hole("/admin/backup").text()).contains(meldung);
    }
}
