package de.teamplaner.service;

import de.teamplaner.dto.ChecklistenAenderungDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Checklistenpunkt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pflegt die Checkliste einer Aufgabe; gespeichert wird sie zusammen mit ihr. */
@Service
@RequiredArgsConstructor
public class ChecklistenService {

    /** Aufzählungszeichen und Kästchen, wie sie beim Einfügen aus Notizen mitkommen: „- [x] Angebot schreiben“. */
    private static final Pattern ZEILE = Pattern.compile("(?:[-*•–](?:\\s+|$))?(?:\\[(?<kreuz>[ xX]?)](?:\\s+|$))?(?<inhalt>.*)");

    private final AufgabeService aufgabeService;

    /**
     * Macht aus jeder Zeile mit Text einen Punkt.
     *
     * @param stelle Position des ersten neuen Punkts; null hängt an
     */
    @Transactional
    public void hinzufuegen(Long aufgabeId, String zeilen, Integer stelle) {
        Aufgabe aufgabe = aufgabeService.findByIdOrThrow(aufgabeId);
        List<Checklistenpunkt> liste = aufgabe.getCheckliste();
        List<Checklistenpunkt> neue = zeilen.lines().map(zeile -> punkt(aufgabe, zeile.strip()))
                .filter(punkt -> !punkt.getInhalt().isEmpty()).toList();
        liste.addAll(stelle == null ? liste.size() : begrenzt(stelle, liste), neue);
        nummerieren(liste);
    }

    @Transactional
    public void aendern(Long aufgabeId, Long punktId, ChecklistenAenderungDTO aenderung) {
        List<Checklistenpunkt> liste = aufgabeService.findByIdOrThrow(aufgabeId).getCheckliste();
        Checklistenpunkt punkt = finden(liste, punktId);
        if (StringUtils.hasText(aenderung.inhalt())) punkt.setInhalt(aenderung.inhalt().strip().replaceAll("\\s+", " "));
        if (aenderung.erledigt() != null) punkt.setErledigt(aenderung.erledigt());
        if (aenderung.stelle() != null) {
            liste.remove(punkt);
            liste.add(begrenzt(aenderung.stelle(), liste), punkt);
            nummerieren(liste);
        }
    }

    @Transactional
    public void loeschen(Long aufgabeId, Long punktId) {
        List<Checklistenpunkt> liste = aufgabeService.findByIdOrThrow(aufgabeId).getCheckliste();
        liste.remove(finden(liste, punktId));
        nummerieren(liste);
    }

    private static Checklistenpunkt punkt(Aufgabe aufgabe, String zeile) {
        Matcher teile = ZEILE.matcher(zeile);
        teile.matches();
        return Checklistenpunkt.builder().aufgabe(aufgabe).inhalt(teile.group("inhalt").strip())
                .erledigt("x".equalsIgnoreCase(teile.group("kreuz"))).build();
    }

    private static Checklistenpunkt finden(List<Checklistenpunkt> liste, Long punktId) {
        return liste.stream().filter(punkt -> punkt.getId().equals(punktId)).findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Checklistenpunkt", punktId));
    }

    private static int begrenzt(int stelle, List<Checklistenpunkt> liste) {
        return Math.max(0, Math.min(stelle, liste.size()));
    }

    private static void nummerieren(List<Checklistenpunkt> liste) {
        for (int i = 0; i < liste.size(); i++) {
            liste.get(i).setPosition(i);
        }
    }
}
