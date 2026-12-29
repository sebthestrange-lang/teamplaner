package de.teamplaner.controller;

import de.teamplaner.dto.KalenderEintragDTO;
import de.teamplaner.service.KalenderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Controller
@RequestMapping("/kalender")
@RequiredArgsConstructor
public class KalenderController {

    private static final DateTimeFormatter MONATSNAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN);

    private final KalenderService kalenderService;

    @GetMapping
    public String monat(@RequestParam(required = false) YearMonth monat, Model model) {
        YearMonth anzeige = monat != null ? monat : YearMonth.now();
        if (anzeige.getYear() < 1 || anzeige.getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Jahr außerhalb des Kalenders");
        }
        model.addAttribute("monatsname", anzeige.format(MONATSNAME));
        model.addAttribute("vorherigerMonat", anzeige.minusMonths(1));
        model.addAttribute("naechsterMonat", anzeige.plusMonths(1));
        model.addAttribute("tage", kalenderService.monatsraster(anzeige));
        model.addAttribute("typen", KalenderEintragDTO.Typ.values());
        return "kalender/monat";
    }
}
