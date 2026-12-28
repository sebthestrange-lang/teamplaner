package de.teamplaner.controller;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Todo;
import de.teamplaner.service.SchnelleingabeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/** Legt Aufgaben und Todos aus einer einzigen Textzeile an und zeigt beim Tippen, was darin erkannt wurde. */
@Controller
@RequiredArgsConstructor
public class SchnelleingabeController {

    private static final String IM_HINTERGRUND = "X-Requested-With=XMLHttpRequest";

    private final SchnelleingabeService schnelleingabeService;

    @GetMapping("/aufgaben/schnell/vorschau")
    public String aufgabeVorschau(@RequestParam("titel") String text, Model model) {
        Aufgabe aufgabe = schnelleingabeService.deuten(Aufgabe.builder().titel(text).build());
        model.addAttribute("text", text);
        model.addAttribute("aufgabe", aufgabe);
        model.addAttribute("vorschlaege", schnelleingabeService.vorschlaegeFuerAufgabe(text));
        model.addAttribute("unklar", schnelleingabeService.unklareAngaben(aufgabe));
        return "fragments/schnelleingabe :: aufgabe";
    }

    @GetMapping("/todos/schnell/vorschau")
    public String todoVorschau(@RequestParam("titel") String text, Model model) {
        model.addAttribute("text", text);
        model.addAttribute("todo", schnelleingabeService.deuten(Todo.builder().titel(text).prioritaet(null).build()));
        return "fragments/schnelleingabe :: todo";
    }

    @PostMapping("/aufgaben/schnell")
    public String aufgabeAnlegen(@Valid @ModelAttribute("aufgabe") Aufgabe eingabe, BindingResult result,
                                 HttpServletRequest request, RedirectAttributes redirectAttributes) {
        if (!hatTitelfehler(result, redirectAttributes)) {
            Aufgabe aufgabe = schnelleingabeService.anlegen(eingabe);
            redirectAttributes.addFlashAttribute("erfolgsMeldung", "„" + aufgabe.getTitel() + "“ wurde angelegt.");
        }
        return Ruecksprung.zurVorherigenSeite(request, "/aufgaben");
    }

    @PostMapping("/todos/schnell")
    public String todoAnlegen(@Valid @ModelAttribute("todo") Todo eingabe, BindingResult result,
                              HttpServletRequest request, RedirectAttributes redirectAttributes) {
        if (!hatTitelfehler(result, redirectAttributes)) {
            Todo todo = schnelleingabeService.anlegen(eingabe);
            redirectAttributes.addFlashAttribute("erfolgsMeldung", "„" + todo.getTitel() + "“ wurde angelegt.");
        }
        return Ruecksprung.zurVorherigenSeite(request, "/todos");
    }

    /** Für die Schnellsuche: Die Seite bleibt offen und erfährt Adresse und Titel des neuen Eintrags. */
    @PostMapping(value = "/aufgaben/schnell", headers = IM_HINTERGRUND)
    public ResponseEntity<String> aufgabeImHintergrundAnlegen(@Valid @ModelAttribute("aufgabe") Aufgabe eingabe, BindingResult result) {
        if (result.hasFieldErrors("titel")) return ResponseEntity.badRequest().build();
        Aufgabe aufgabe = schnelleingabeService.anlegen(eingabe);
        return ResponseEntity.created(URI.create("/aufgaben/" + aufgabe.getId())).body(aufgabe.getTitel());
    }

    @PostMapping(value = "/todos/schnell", headers = IM_HINTERGRUND)
    public ResponseEntity<String> todoImHintergrundAnlegen(@Valid @ModelAttribute("todo") Todo eingabe, BindingResult result) {
        if (result.hasFieldErrors("titel")) return ResponseEntity.badRequest().build();
        return ResponseEntity.created(URI.create("/todos")).body(schnelleingabeService.anlegen(eingabe).getTitel());
    }

    /** Nur der Titel kommt vom Benutzer; Pflichtfelder wie den Status setzt erst der Service. */
    private boolean hatTitelfehler(BindingResult result, RedirectAttributes redirectAttributes) {
        if (!result.hasFieldErrors("titel")) return false;
        redirectAttributes.addFlashAttribute("fehlerMeldung", result.getFieldError("titel").getDefaultMessage());
        return true;
    }
}
