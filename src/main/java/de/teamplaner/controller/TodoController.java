package de.teamplaner.controller;

import de.teamplaner.dto.TodoFilterDTO;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.TodoWiederholung;
import de.teamplaner.service.TodoService;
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

@Controller
@RequestMapping("/todos")
@RequiredArgsConstructor
public class TodoController {

    private final TodoService todoService;

    @GetMapping
    public String liste(@ModelAttribute TodoFilterDTO filter, Model model) {
        model.addAttribute("todos", todoService.mitFilter(filter));
        model.addAttribute("filter", filter);
        return "todos/liste";
    }

    private String formular(String aktion, Model model) {
        model.addAttribute("aktion", aktion);
        model.addAttribute("wiederholungen", TodoWiederholung.values());
        return "todos/formular";
    }

    @GetMapping("/neu")
    public String neuFormular(Model model) {
        model.addAttribute("todo", new Todo());
        return formular("Neues Todo", model);
    }

    @PostMapping
    public String erstellen(@Valid @ModelAttribute("todo") Todo todo,
                            BindingResult result,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return formular("Neues Todo", model);
        }
        todoService.speichern(todo);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Todo wurde angelegt.");
        return "redirect:/todos";
    }

    @GetMapping("/{id}/bearbeiten")
    public String bearbeitenFormular(@PathVariable Long id, Model model) {
        model.addAttribute("todo", todoService.findByIdOrThrow(id));
        return formular("Todo bearbeiten", model);
    }

    @PostMapping("/{id}/bearbeiten")
    public String aktualisieren(@PathVariable Long id,
                                @Valid @ModelAttribute("todo") Todo formDaten,
                                BindingResult result,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        Todo todo = todoService.findByIdOrThrow(id);
        if (result.hasErrors()) {
            formDaten.setId(id);
            return formular("Todo bearbeiten", model);
        }
        todo.setTitel(formDaten.getTitel());
        todo.setBeschreibung(formDaten.getBeschreibung());
        todo.setPrioritaet(formDaten.getPrioritaet());
        todo.setFaelligAm(formDaten.getFaelligAm());
        todo.setWiederholung(formDaten.getWiederholung() != null ? formDaten.getWiederholung() : TodoWiederholung.KEINE);
        todoService.speichern(todo);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Todo wurde aktualisiert.");
        return "redirect:/todos";
    }

    @PostMapping("/{id}/erledigt")
    public String erledigtToggle(@PathVariable Long id, HttpServletRequest request,
                                 RedirectAttributes redirectAttributes) {
        Todo todo = todoService.erledigtToggle(id);
        String meldung = todo.isErledigt() ? "Todo als erledigt markiert." : "Todo wieder geöffnet.";
        redirectAttributes.addFlashAttribute("erfolgsMeldung", meldung);
        return Ruecksprung.zurVorherigenSeite(request, "/todos");
    }

    /** Für Seiten, die offen bleiben: Eine leere Antwort unterscheidet Erfolg eindeutig von einer Login-Seite. */
    @PostMapping(value = "/{id}/erledigt", headers = "X-Requested-With=XMLHttpRequest")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void erledigtImHintergrund(@PathVariable Long id) {
        todoService.erledigtToggle(id);
    }

    @PostMapping("/{id}/loeschen")
    public String loeschen(@PathVariable Long id, HttpServletRequest request,
                           RedirectAttributes redirectAttributes) {
        todoService.loeschen(id);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Todo wurde gelöscht.");
        return Ruecksprung.zurVorherigenSeite(request, "/todos");
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> csvExport(@ModelAttribute TodoFilterDTO filter) {
        CsvDokument csv = new CsvDokument(
                "ID", "Titel", "Beschreibung", "Priorität", "Status", "Fällig am", "Wiederholung", "Erledigt am", "Erstellt am");
        for (Todo todo : todoService.mitFilter(filter)) {
            csv.zeile(todo.getId(),
                    todo.getTitel(),
                    todo.getBeschreibung(),
                    todo.getPrioritaet(),
                    todo.isErledigt() ? "Erledigt" : "Offen",
                    todo.getFaelligAm(),
                    todo.getWiederholung().getBezeichnung(),
                    todo.getErledigtAm(),
                    todo.getErstelltAm());
        }
        return csv.alsDownload("todos.csv");
    }
}
