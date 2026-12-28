package de.teamplaner.dto;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.ProjektStatus;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;

/** Gemeinsame Kalendersicht auf alles, was einen Fälligkeitstag hat. */
public record KalenderEintragDTO(Typ typ, Long id, String titel, LocalDate datum, boolean erledigt) {

    @Getter
    @RequiredArgsConstructor
    public enum Typ {
        PROJEKT("Projekt", "folder2-open"),
        AUFGABE("Aufgabe", "check2-square"),
        TODO("Todo", "list-check");

        private final String bezeichnung;
        private final String bootstrapIcon;
    }

    public static KalenderEintragDTO von(Projekt projekt) {
        return new KalenderEintragDTO(Typ.PROJEKT, projekt.getId(), projekt.getName(), projekt.getFaelligAm(),
                projekt.getStatus() == ProjektStatus.ABGESCHLOSSEN);
    }

    public static KalenderEintragDTO von(Aufgabe aufgabe) {
        return new KalenderEintragDTO(Typ.AUFGABE, aufgabe.getId(), aufgabe.getTitel(), aufgabe.getFaelligAm(),
                aufgabe.getStatus() == AufgabenStatus.ABGESCHLOSSEN);
    }

    public static KalenderEintragDTO von(Todo todo) {
        return new KalenderEintragDTO(Typ.TODO, todo.getId(), todo.getTitel(), todo.getFaelligAm(), todo.isErledigt());
    }

    public boolean ueberfaellig() {
        return !erledigt && datum.isBefore(LocalDate.now());
    }
}
