package de.teamplaner.dto;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Ein Tag im Monatsraster; Tage der Nachbarmonate füllen die erste und letzte Woche auf. */
public record KalenderTagDTO(LocalDate datum, boolean imMonat, List<KalenderEintragDTO> eintraege) {

    private static final DateTimeFormatter WOCHENTAG = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN);

    public String wochentag() {
        return datum.format(WOCHENTAG);
    }

    public boolean heute() {
        return datum.equals(LocalDate.now());
    }
}
