package de.teamplaner.dto;

import java.util.List;

/** Alle Treffer einer Art, z. B. Aufgaben. */
public record SuchgruppeDTO(String titel, String icon, List<SuchtrefferDTO> treffer) {

    /** Die ersten Treffer für eine kompakte Anzeige. */
    public SuchgruppeDTO gekuerzt(int hoechstens) {
        return new SuchgruppeDTO(titel, icon, treffer.stream().limit(hoechstens).toList());
    }
}
