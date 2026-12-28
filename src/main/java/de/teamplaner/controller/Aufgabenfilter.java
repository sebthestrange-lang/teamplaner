package de.teamplaner.controller;

import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.service.MitarbeiterService;
import de.teamplaner.service.ProjektService;
import de.teamplaner.service.TagService;
import de.teamplaner.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Liefert die Auswahllisten der Filterleiste, die Liste, Board und Zeitplan gemeinsam haben. */
@Component
@RequiredArgsConstructor
class Aufgabenfilter {

    private final TeamService teamService;
    private final ProjektService projektService;
    private final MitarbeiterService mitarbeiterService;
    private final TagService tagService;

    void auswahlBereitstellen(AufgabeFilterDTO filter, Model model) {
        model.addAttribute("teams", teamService.alleTeams());
        model.addAttribute("projekte", projektService.alleProjekte());
        model.addAttribute("mitarbeiter", mitarbeiterService.alleMitarbeiter());
        model.addAttribute("aufgabenStatus", AufgabenStatus.values());
        model.addAttribute("prioritaeten", Prioritaet.values());
        model.addAttribute("tags", tagService.alleTags());
        model.addAttribute("filter", filter);
        model.addAttribute("mitLangeErledigten", "?" + ServletUriComponentsBuilder.fromCurrentRequest()
                .replaceQueryParam("alle", true).build().getQuery());
    }
}
