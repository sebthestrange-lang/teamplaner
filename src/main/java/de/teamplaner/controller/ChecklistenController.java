package de.teamplaner.controller;

import de.teamplaner.dto.ChecklistenAenderungDTO;
import de.teamplaner.service.ChecklistenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Änderungen im Hintergrund der Detailseite; die Seite holt sich danach die neue Liste selbst. */
@RestController
@RequestMapping("/aufgaben/{aufgabeId}/checkliste")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
public class ChecklistenController {

    private final ChecklistenService checklistenService;

    @PostMapping
    public void hinzufuegen(@PathVariable Long aufgabeId, @RequestParam String punkte, @RequestParam(required = false) Integer stelle) {
        checklistenService.hinzufuegen(aufgabeId, punkte, stelle);
    }

    @PostMapping("/{punktId}")
    public void aendern(@PathVariable Long aufgabeId, @PathVariable Long punktId, @ModelAttribute ChecklistenAenderungDTO aenderung) {
        checklistenService.aendern(aufgabeId, punktId, aenderung);
    }

    @PostMapping("/{punktId}/loeschen")
    public void loeschen(@PathVariable Long aufgabeId, @PathVariable Long punktId) {
        checklistenService.loeschen(aufgabeId, punktId);
    }
}
