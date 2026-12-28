package de.teamplaner.controller;

import de.teamplaner.dto.PasswortAendernDTO;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.service.BenutzerService;
import de.teamplaner.service.MitarbeiterService;
import de.teamplaner.service.PasswortRegeln;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profil")
@RequiredArgsConstructor
public class ProfilController {

    private final BenutzerService benutzerService;
    private final MitarbeiterService mitarbeiterService;

    @GetMapping
    public String profil(Model model) {
        model.addAttribute("passwortForm", new PasswortAendernDTO());
        return profilseite(model);
    }

    /** Den Mitarbeiter sucht der Formatter aus WebConfig – nur in der eigenen Organisation. */
    @PostMapping("/mitarbeiter")
    public String mitarbeiterZuordnen(@RequestParam(required = false) Mitarbeiter mitarbeiter,
                                      HttpServletRequest request, RedirectAttributes redirectAttributes) {
        benutzerService.mitarbeiterZuordnen(mitarbeiter);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", mitarbeiter == null
                ? "Die Verknüpfung wurde aufgehoben."
                : "Dein Konto gehört jetzt zu " + mitarbeiter.getVollstaendigerName() + ".");
        return Ruecksprung.zurVorherigenSeite(request, "/profil");
    }

    @PostMapping("/passwort")
    public String passwortAendern(@Valid @ModelAttribute("passwortForm") PasswortAendernDTO dto,
                                  BindingResult result,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        PasswortRegeln.verstoss(dto.getNeuesPasswort(), dto.getPasswortBestaetigung())
                .ifPresent(meldung -> result.rejectValue("neuesPasswort", "passwort.ungueltig", meldung));
        if (!result.hasErrors()
                && !benutzerService.eigenesPasswortAendern(dto.getAktuellesPasswort(), dto.getNeuesPasswort())) {
            result.rejectValue("aktuellesPasswort", "passwort.falsch", "Das aktuelle Passwort ist nicht richtig.");
        }
        if (result.hasErrors()) {
            return profilseite(model);
        }
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Passwort wurde geändert.");
        return "redirect:/profil";
    }

    private String profilseite(Model model) {
        model.addAttribute("benutzer", benutzerService.aktuellerBenutzer());
        model.addAttribute("mitarbeiter", mitarbeiterService.alleMitarbeiter());
        return "profil";
    }
}
