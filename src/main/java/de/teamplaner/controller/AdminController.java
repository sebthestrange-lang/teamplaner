package de.teamplaner.controller;

import de.teamplaner.service.BackupService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Path;

@Controller
@RequiredArgsConstructor
public class AdminController {

    private final BackupService backupService;

    @GetMapping("/admin/backup")
    public String backupPage() {
        return "admin/backup";
    }

    @PostMapping("/admin/backup/create")
    public ResponseEntity<Resource> createBackup() throws IOException {
        Path datei = backupService.erstellen();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + datei.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(datei));
    }

    @PostMapping("/admin/backup/restore")
    public String restoreUpload(@RequestParam("file") MultipartFile file,
                                RedirectAttributes redirectAttributes) throws IOException {
        try {
            Path datei = backupService.ablegen(file);
            redirectAttributes.addFlashAttribute("sicherungsdatei", datei.toString().replace('\\', '/'));
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("fehlerMeldung", e.getMessage());
        }
        return "redirect:/admin/backup";
    }
}
