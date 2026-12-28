package de.teamplaner.dto;

import de.teamplaner.model.Projekt;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * Die Balken eines Projekts.
 *
 * @param projekt  null für Aufgaben ohne Projekt
 * @param balken   nach Beginn sortiert, nie leer
 * @param erledigt erledigte Aufgaben des ganzen Projekts, auch wenn der Filter sie ausblendet
 */
public record ZeitplanGruppeDTO(Projekt projekt, List<ZeitplanBalkenDTO> balken, long erledigt, long gesamt) {

    public LocalDate von() {
        return balken.get(0).von();
    }

    public LocalDate bis() {
        return balken.stream().map(ZeitplanBalkenDTO::bis).max(Comparator.naturalOrder()).orElseThrow();
    }

    public long fortschritt() {
        return gesamt == 0 ? 0 : erledigt * 100 / gesamt;
    }

    /** Um so viele Tage reicht die letzte Aufgabe über die Fälligkeit des Projekts hinaus. */
    public long tageUeberFrist() {
        if (projekt == null || projekt.getFaelligAm() == null) return 0;
        return Math.max(0, ChronoUnit.DAYS.between(projekt.getFaelligAm(), bis()));
    }
}
