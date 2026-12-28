package de.teamplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BackupServiceTest {

    @TempDir private Path ablage;

    private final AuditService auditService = mock(AuditService.class);

    private BackupService service() {
        return new BackupService(mock(JdbcTemplate.class), auditService, ablage.resolve("sicherungen").toString());
    }

    private static MockMultipartFile upload(String dateiname, String inhalt) {
        return new MockMultipartFile("file", dateiname, null, inhalt.getBytes());
    }

    @Test
    void ablegen_pfadImDateinamen_bestimmtDenSpeicherortNicht() throws IOException {
        Path datei = service().ablegen(upload("../../boese.SQL", "SELECT 1;"));

        assertThat(datei.getParent()).isEqualTo(ablage.resolve("sicherungen"));
        assertThat(datei.getFileName().toString()).matches("restore_\\d{8}_\\d{6}\\.sql");
        assertThat(datei).hasContent("SELECT 1;");
        try (var inhalt = Files.walk(ablage)) {
            assertThat(inhalt.filter(Files::isRegularFile)).containsExactly(datei);
        }
        verify(auditService).log("Sicherung", null, "UPLOAD");
    }

    @ParameterizedTest
    @CsvSource({"bild.png, x", "ohne-endung, x", "leer.sql, ''"})
    void ablegen_falscheEndungOderLeereDatei_wirdAbgelehnt(String dateiname, String inhalt) {
        assertThatThrownBy(() -> service().ablegen(upload(dateiname, inhalt)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining(".sql");
        assertThat(ablage).isEmptyDirectory();
    }
}
