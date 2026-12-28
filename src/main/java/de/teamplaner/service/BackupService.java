package de.teamplaner.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class BackupService {

    private static final DateTimeFormatter ZEITSTEMPEL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final String ENDUNG = "sql";

    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;
    private final Path verzeichnis;

    public BackupService(JdbcTemplate jdbcTemplate, AuditService auditService,
                         @Value("${teamplaner.backup-verzeichnis}") String verzeichnis) {
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
        this.verzeichnis = Path.of(verzeichnis);
    }

    /** Schreibt den kompletten Inhalt der laufenden Datenbank als SQL-Skript und liefert die Datei. */
    public Path erstellen() throws IOException {
        Path datei = neueDatei("backup");
        jdbcTemplate.query("SCRIPT DROP TO ? CHARSET 'UTF-8'", zeile -> { }, datei.toAbsolutePath().toString());
        auditService.log("Sicherung", null, "CREATE");
        return datei;
    }

    /** Legt eine hochgeladene Sicherung ab. Der Dateiname kommt vom Server, nie aus dem Upload. */
    public Path ablegen(MultipartFile upload) throws IOException {
        if (upload.isEmpty() || !ENDUNG.equalsIgnoreCase(StringUtils.getFilenameExtension(upload.getOriginalFilename()))) {
            throw new IllegalStateException("Bitte eine Sicherungsdatei mit der Endung ." + ENDUNG + " auswählen.");
        }
        Path datei = neueDatei("restore");
        try (InputStream inhalt = upload.getInputStream()) {
            Files.copy(inhalt, datei, StandardCopyOption.REPLACE_EXISTING);
        }
        auditService.log("Sicherung", null, "UPLOAD");
        return datei;
    }

    private Path neueDatei(String praefix) throws IOException {
        Files.createDirectories(verzeichnis);
        return verzeichnis.resolve(praefix + "_" + LocalDateTime.now().format(ZEITSTEMPEL) + "." + ENDUNG);
    }
}
