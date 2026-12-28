package de.teamplaner.controller;

import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.service.ZeitplanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDate;

@Controller
@RequestMapping("/zeitplan")
@RequiredArgsConstructor
public class ZeitplanController {

    private final ZeitplanService zeitplanService;
    private final Aufgabenfilter aufgabenfilter;

    @GetMapping
    public String zeitplan(@ModelAttribute AufgabeFilterDTO filter, Model model) {
        model.addAttribute("plan", zeitplanService.erstellen(filter));
        model.addAttribute("heute", LocalDate.now());
        aufgabenfilter.auswahlBereitstellen(filter, model);
        return "aufgaben/zeitplan";
    }
}
