package de.teamplaner.controller;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Todo;
import de.teamplaner.service.SchnelleingabeService;
import de.teamplaner.service.SucheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/suche")
@RequiredArgsConstructor
public class SucheController {

    private static final int TREFFER_JE_GRUPPE = 5;

    private final SucheService sucheService;
    private final SchnelleingabeService schnelleingabeService;

    @GetMapping
    public String suche(@RequestParam(required = false, defaultValue = "") String q, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("gruppen", sucheService.suchen(q));
        return "suche/ergebnisse";
    }

    /** Einträge für die Schnellsuche: die besten Treffer und das Anlegen genau dieses Textes. */
    @GetMapping("/schnell")
    public String schnellsuche(@RequestParam String q, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("gruppen", sucheService.suchen(q).stream()
                .map(gruppe -> gruppe.gekuerzt(TREFFER_JE_GRUPPE)).toList());
        model.addAttribute("aufgabe", schnelleingabeService.deuten(Aufgabe.builder().titel(q).build()));
        model.addAttribute("todo", schnelleingabeService.deuten(Todo.builder().titel(q).prioritaet(null).build()));
        return "suche/schnell";
    }
}
