package de.teamplaner.dto;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.enums.Tagesabschnitt;

import java.util.List;
import java.util.Map;

/** @param heuteErledigt eigene Aufgaben, die heute abgeschlossen wurden */
public record MeinTagDTO(Map<Tagesabschnitt, List<MeineAufgabeDTO>> abschnitte, List<Aufgabe> heuteErledigt) {

    /** Offene Aufgaben, die heute dran oder schon überfällig sind. */
    public long offenHeute() {
        return abschnitte.entrySet().stream()
                .filter(abschnitt -> abschnitt.getKey().istHeuteDran())
                .mapToLong(abschnitt -> abschnitt.getValue().size())
                .sum();
    }
}
