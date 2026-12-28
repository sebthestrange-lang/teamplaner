package de.teamplaner.controller;

import de.teamplaner.dto.BenutzerFormDTO;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.service.BenutzerService;
import de.teamplaner.service.OrganisationService;
import de.teamplaner.service.PasswortRegeln;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
@RequestMapping("/benutzer")
@RequiredArgsConstructor
public class BenutzerController {

    private final BenutzerService benutzerService;
    private final OrganisationService organisationService;

    @GetMapping
    public String liste(Model model) {
        model.addAttribute("benutzer", benutzerService.findAll());
        return "benutzer/liste";
    }

    @GetMapping("/neu")
    public String neuFormular(Model model) {
        BenutzerFormDTO dto = new BenutzerFormDTO();
        dto.setAktiv(true);
        model.addAttribute("benutzerForm", dto);
        return neuanlageFormular(model);
    }

    private String neuanlageFormular(Model model) {
        model.addAttribute("rollen", Rolle.values());
        model.addAttribute("organisationen", organisationService.alle());
        model.addAttribute("aktion", "Neuer Benutzer");
        model.addAttribute("istNeu", true);
        return "benutzer/formular";
    }

    private String aenderungsFormular(Model model) {
        model.addAttribute("rollen", Rolle.values());
        model.addAttribute("aktion", "Benutzer bearbeiten");
        model.addAttribute("istNeu", false);
        return "benutzer/formular";
    }

    @PostMapping
    public String erstellen(@Valid @ModelAttribute("benutzerForm") BenutzerFormDTO dto,
                            BindingResult result,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        if (dto.getOrganisationId() == null) {
            result.rejectValue("organisationId", "organisation.fehlt", "Bitte eine Organisation auswählen.");
        }
        if (!result.hasFieldErrors("benutzername") && benutzerService.istBenutzernameVergeben(dto.getBenutzername())) {
            result.rejectValue("benutzername", "benutzername.vergeben", "Dieser Benutzername ist bereits vergeben.");
        }
        passwortPruefen(dto, result);
        if (result.hasErrors()) {
            return neuanlageFormular(model);
        }
        benutzerService.speichern(dto, null);
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Benutzer '" + dto.getBenutzername() + "' wurde angelegt.");
        return "redirect:/benutzer";
    }

    private void passwortPruefen(BenutzerFormDTO dto, BindingResult result) {
        PasswortRegeln.verstoss(dto.getPasswort(), dto.getPasswortBestaetigung())
                .ifPresent(meldung -> result.rejectValue("passwort", "passwort.ungueltig", meldung));
    }

    @GetMapping("/{id}/bearbeiten")
    public String bearbeitenFormular(@PathVariable Long id, Model model) {
        Benutzer benutzer = benutzerService.findByIdOrThrow(id);
        BenutzerFormDTO dto = new BenutzerFormDTO();
        dto.setId(benutzer.getId());
        dto.setBenutzername(benutzer.getBenutzername());
        dto.setAnzeigename(benutzer.getAnzeigename());
        dto.setRolle(benutzer.getRolle());
        dto.setAktiv(benutzer.isAktiv());
        model.addAttribute("benutzerForm", dto);
        return aenderungsFormular(model);
    }

    @PostMapping("/{id}")
    public String aktualisieren(@PathVariable Long id,
                                @Valid @ModelAttribute("benutzerForm") BenutzerFormDTO dto,
                                BindingResult result,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (StringUtils.hasLength(dto.getPasswort())) {
            passwortPruefen(dto, result);
        }
        if (result.hasErrors()) {
            return aenderungsFormular(model);
        }
        Benutzer existing = benutzerService.findByIdOrThrow(id);
        try {
            benutzerService.speichern(dto, existing);
        } catch (IllegalStateException e) {
            result.reject("benutzer.selbst", e.getMessage());
            return aenderungsFormular(model);
        }
        redirectAttributes.addFlashAttribute("erfolgsMeldung", "Benutzer wurde aktualisiert.");
        return "redirect:/benutzer";
    }

    @GetMapping("/{id}/passwort")
    public String passwortFormular(@PathVariable Long id, Model model) {
        model.addAttribute("benutzer", benutzerService.findByIdOrThrow(id));
        return "benutzer/passwort";
    }

    @PostMapping("/{id}/passwort")
    public String passwortSetzen(@PathVariable Long id,
                                 @RequestParam String neuesPasswort,
                                 @RequestParam String passwortBestaetigung,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        Benutzer benutzer = benutzerService.findByIdOrThrow(id);
        Optional<String> verstoss = PasswortRegeln.verstoss(neuesPasswort, passwortBestaetigung);
        if (verstoss.isPresent()) {
            model.addAttribute("benutzer", benutzer);
            model.addAttribute("fehler", verstoss.get());
            return "benutzer/passwort";
        }
        benutzerService.passwortSetzen(id, neuesPasswort);
        redirectAttributes.addFlashAttribute("erfolgsMeldung",
                "Passwort für '" + benutzer.getBenutzername() + "' wurde geändert.");
        return "redirect:/benutzer";
    }

    @PostMapping("/{id}/loeschen")
    public String loeschen(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            benutzerService.loeschen(id);
            redirectAttributes.addFlashAttribute("erfolgsMeldung", "Benutzer wurde gelöscht.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("fehlerMeldung", e.getMessage());
        }
        return "redirect:/benutzer";
    }

}
