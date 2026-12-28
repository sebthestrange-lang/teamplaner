package de.teamplaner.controller;

import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.service.*;
import de.teamplaner.util.CsvDokument;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/aufgaben")
@RequiredArgsConstructor
public class AufgabeController {

    private final AufgabeService aufgabeService;
    private final ProjektService projektService;
    private final MitarbeiterService mitarbeiterService;
    private final Aufgabenfilter aufgabenfilter;
    private final TagService tagService;
    private final KommentarService kommentarService;
    private final BenutzerService benutzerService;

    @GetMapping
    public String liste(@ModelAttribute AufgabeFilterDTO filter, Model model) {
        model.addAttribute("uebersicht", aufgabeService.uebersicht(filter));
        aufgabenfilter.auswahlBereitstellen(filter, model);
        return "aufgaben/liste";
    }

    @GetMapping("/board")
    public String board(@ModelAttribute AufgabeFilterDTO filter, Model model) {
        filter.setStatus(null); // Im Board sind die Status die Spalten
        model.addAttribute("uebersicht", aufgabeService.uebersicht(filter));
        aufgabenfilter.auswahlBereitstellen(filter, model);
        return "aufgaben/board";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Aufgabe aufgabe = aufgabeService.findByIdOrThrow(id);
        model.addAttribute("aufgabe", aufgabe);
        model.addAttribute("kommentare", kommentarService.fuerAufgabe(id));
        model.addAttribute("moeglicheBlocker", aufgabeService.moeglicheBlocker(aufgabe));
        return "aufgaben/detail";
    }

    @GetMapping("/neu")
    public String neuFormular(@RequestParam(required = false) Long projektId, Model model) {
        Aufgabe aufgabe = new Aufgabe();
        aufgabe.setStatus(AufgabenStatus.OFFEN);
        aufgabe.setPrioritaet(Prioritaet.MITTEL);
        if (projektId != null) {
            aufgabe.setProjekt(projektService.findByIdOrThrow(projektId));
        }
        model.addAttribute("aufgabe", aufgabe);
        return formular("Neue Aufgabe", model);
    }

    private String formular(String aktion, Model model) {
        model.addAttribute("projekte", projektService.alleProjekte());
        model.addAttribute("mitarbeiter", mitarbeiterService.alleMitarbeiter());
        model.addAttribute("aufgabenStatus", AufgabenStatus.values());
        model.addAttribute("prioritaeten", Prioritaet.values());
        model.addAttribute("alleTags", tagService.alleTags());
        model.addAttribute("aktion", aktion);
        return "aufgaben/formular";
    }

    /** Tags, die es inzwischen nicht mehr gibt, fallen weg, statt das ganze Formular scheitern zu lassen. */
    private void tagsSetzen(Aufgabe aufgabe, List<Long> tagIds) {
        aufgabe.getTags().clear();
        if (tagIds != null) {
            tagService.alleTags().stream()
                    .filter(tag -> tagIds.contains(tag.getId()))
                    .forEach(aufgabe.getTags()::add);
        }
    }

    @PostMapping
    public String erstellen(@Valid @ModelAttribute("aufgabe") Aufgabe aufgabe,
                            BindingResult result,
                            @RequestParam(required = false) List<Long> tagIds,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        tagsSetzen(aufgabe, tagIds);
        if (result.hasErrors()) {
            return formular("Neue Aufgabe", model);
        }
        aufgabeService.speichern(aufgabe);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Aufgabe wurde erstellt.");
        return "redirect:/aufgaben";
    }

    @GetMapping("/{id}/bearbeiten")
    public String bearbeitenFormular(@PathVariable Long id, Model model) {
        model.addAttribute("aufgabe", aufgabeService.findByIdOrThrow(id));
        return formular("Aufgabe bearbeiten", model);
    }

    @PostMapping("/{id}")
    public String aktualisieren(@PathVariable Long id,
                                @Valid @ModelAttribute("aufgabe") Aufgabe formDaten,
                                BindingResult result,
                                @RequestParam(required = false) List<Long> tagIds,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        Aufgabe aufgabe = aufgabeService.findByIdOrThrow(id);
        if (result.hasErrors()) {
            formDaten.setId(id);
            tagsSetzen(formDaten, tagIds);
            return formular("Aufgabe bearbeiten", model);
        }
        aufgabe.setTitel(formDaten.getTitel());
        aufgabe.setBeschreibung(formDaten.getBeschreibung());
        aufgabe.setPrioritaet(formDaten.getPrioritaet());
        aufgabe.setProjekt(formDaten.getProjekt());
        aufgabe.setMitarbeiter(formDaten.getMitarbeiter());
        aufgabe.setBeginnAm(formDaten.getBeginnAm());
        aufgabe.setFaelligAm(formDaten.getFaelligAm());
        tagsSetzen(aufgabe, tagIds);
        aufgabeService.statusAendern(aufgabe, formDaten.getStatus());
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Aufgabe wurde aktualisiert.");
        return "redirect:/aufgaben/" + id;
    }

    @PostMapping("/{id}/kommentar")
    public String kommentarHinzufuegen(@PathVariable Long id,
                                       @RequestParam String inhalt) {
        if (inhalt != null && !inhalt.isBlank()) {
            Aufgabe aufgabe = aufgabeService.findByIdOrThrow(id);
            kommentarService.anlegen(aufgabe, benutzerService.aktuellerBenutzer(), inhalt);
        }
        return "redirect:/aufgaben/" + id;
    }

    @PostMapping("/{id}/kommentar/{kommentarId}/loeschen")
    public String kommentarLoeschen(@PathVariable Long id, @PathVariable Long kommentarId) {
        kommentarService.loeschen(kommentarId);
        return "redirect:/aufgaben/" + id;
    }

    @PostMapping("/{id}/abhaengigkeit")
    public String abhaengigkeitHinzufuegen(@PathVariable Long id,
                                           @RequestParam(required = false) Long blockiertVonId,
                                           RedirectAttributes redirectAttributes) {
        if (blockiertVonId != null) {
            try {
                aufgabeService.abhaengigkeitHinzufuegen(id, blockiertVonId);
            } catch (IllegalStateException e) {
                redirectAttributes.addFlashAttribute("fehlerMeldung", e.getMessage());
            }
        }
        return "redirect:/aufgaben/" + id;
    }

    @PostMapping("/{id}/abhaengigkeit/{blockiertVonId}/loeschen")
    public String abhaengigkeitEntfernen(@PathVariable Long id,
                                         @PathVariable Long blockiertVonId) {
        aufgabeService.abhaengigkeitEntfernen(id, blockiertVonId);
        return "redirect:/aufgaben/" + id;
    }

    @PostMapping("/{id}/status")
    public String statusAendern(@PathVariable Long id,
                                @RequestParam AufgabenStatus status,
                                HttpServletRequest request) {
        aufgabeService.statusAendern(id, status);
        return Ruecksprung.zurVorherigenSeite(request, "/aufgaben");
    }

    /** Für das Kanban-Board: Eine leere Antwort unterscheidet Erfolg eindeutig von einer Login-Seite. */
    @PostMapping(value = "/{id}/status", headers = "X-Requested-With=XMLHttpRequest")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void statusAendernImBoard(@PathVariable Long id, @RequestParam AufgabenStatus status) {
        aufgabeService.statusAendern(id, status);
    }

    /** Für „Mein Tag“ und den Zeitplan; beide Seiten schicken immer den ganzen Zeitraum. */
    @PostMapping("/{id}/termin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void terminieren(@PathVariable Long id, @RequestParam(required = false) LocalDate beginnAm,
                            @RequestParam(required = false) LocalDate faelligAm) {
        aufgabeService.terminieren(id, beginnAm, faelligAm);
    }

    @PostMapping("/{id}/loeschen")
    public String loeschen(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        aufgabeService.loeschen(id);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Aufgabe wurde gelöscht.");
        return "redirect:/aufgaben";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> csvExport(@ModelAttribute AufgabeFilterDTO filter) {
        CsvDokument csv = new CsvDokument(
                "ID", "Titel", "Projekt", "Mitarbeiter", "Priorität", "Status", "Fällig am", "Erstellt am", "Beginn");
        for (Aufgabe aufgabe : aufgabeService.mitFilter(filter)) {
            csv.zeile(aufgabe.getId(),
                    aufgabe.getTitel(),
                    aufgabe.getProjekt() != null ? aufgabe.getProjekt().getName() : null,
                    aufgabe.getMitarbeiter() != null ? aufgabe.getMitarbeiter().getVollstaendigerName() : null,
                    aufgabe.getPrioritaet().getBezeichnung(),
                    aufgabe.getStatus().getBezeichnung(),
                    aufgabe.getFaelligAm(),
                    aufgabe.getErstelltAm(),
                    aufgabe.getBeginnAm());
        }
        return csv.alsDownload("aufgaben.csv");
    }
}
