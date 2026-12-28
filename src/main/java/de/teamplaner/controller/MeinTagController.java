package de.teamplaner.controller;

import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.service.BenutzerService;
import de.teamplaner.service.MeinTagService;
import de.teamplaner.service.MitarbeiterService;
import de.teamplaner.service.TodoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Controller
@RequestMapping("/mein-tag")
@RequiredArgsConstructor
public class MeinTagController {

    private final MeinTagService meinTagService;
    private final BenutzerService benutzerService;
    private final MitarbeiterService mitarbeiterService;
    private final TodoService todoService;

    @GetMapping
    public String meinTag(Model model) {
        Benutzer benutzer = benutzerService.aktuellerBenutzer();
        LocalDate heute = LocalDate.now();
        model.addAttribute("gruss", gruss(LocalTime.now()));
        model.addAttribute("heute", heute);
        if (benutzer.getMitarbeiter() == null) {
            return verknuepfen(benutzer, model);
        }
        model.addAttribute("ich", benutzer.getMitarbeiter());
        model.addAttribute("meinTag", meinTagService.fuer(benutzer.getMitarbeiter()));
        model.addAttribute("todos", todoService.faelligBisHeute());
        model.addAttribute("naechsterMontag", heute.with(TemporalAdjusters.next(DayOfWeek.MONDAY)));
        return "mein-tag/tag";
    }

    /** Ohne Verknüpfung gibt es keine eigenen Aufgaben; ein gleichnamiger Mitarbeiter wird vorgeschlagen. */
    private String verknuepfen(Benutzer benutzer, Model model) {
        List<Mitarbeiter> alle = mitarbeiterService.alleMitarbeiter();
        model.addAttribute("benutzer", benutzer);
        model.addAttribute("mitarbeiter", alle);
        model.addAttribute("vorschlag", alle.stream()
                .filter(mitarbeiter -> mitarbeiter.getVollstaendigerName().equalsIgnoreCase(benutzer.getAnzeigename()))
                .findFirst().orElse(null));
        return "mein-tag/verknuepfen";
    }

    static String gruss(LocalTime uhrzeit) {
        if (uhrzeit.getHour() < 5 || uhrzeit.getHour() >= 18) return "Guten Abend";
        return uhrzeit.getHour() < 11 ? "Guten Morgen" : "Guten Tag";
    }
}
