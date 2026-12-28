package de.teamplaner.dto;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.enums.AufgabenStatus;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Aufgaben für Liste und Board.
 *
 * @param ausgeblendet so viele passende Aufgaben fehlen, weil sie schon lange erledigt sind
 */
public record AufgabenUebersichtDTO(List<Aufgabe> aufgaben, long ausgeblendet) {

    /** Jede Spalte ist vorhanden, auch wenn sie leer ist. */
    public Map<AufgabenStatus, List<Aufgabe>> spalten() {
        Map<AufgabenStatus, List<Aufgabe>> spalten = new EnumMap<>(AufgabenStatus.class);
        for (AufgabenStatus status : AufgabenStatus.values()) {
            spalten.put(status, new ArrayList<>());
        }
        aufgaben.forEach(aufgabe -> spalten.get(aufgabe.getStatus()).add(aufgabe));
        return spalten;
    }
}
