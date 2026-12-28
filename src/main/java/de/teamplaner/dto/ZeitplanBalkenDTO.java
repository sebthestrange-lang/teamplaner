package de.teamplaner.dto;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.enums.AufgabenStatus;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/** Eine Aufgabe auf der Zeitachse; von und bis sind die dargestellten Tage, beide eingeschlossen. */
public record ZeitplanBalkenDTO(Aufgabe aufgabe, LocalDate von, LocalDate bis) {

    /**
     * Ohne festgelegten Beginn startet der Balken an dem Tag, an dem die Aufgabe angelegt wurde,
     * und Erledigtes endet am Tag des Abschlusses. Leer, wenn es kein Ende gibt.
     */
    public static Optional<ZeitplanBalkenDTO> aus(Aufgabe aufgabe) {
        LocalDate bis = aufgabe.getAbgeschlossenAm() != null ? aufgabe.getAbgeschlossenAm().toLocalDate() : aufgabe.getFaelligAm();
        if (bis == null) return Optional.empty();
        LocalDate von = aufgabe.getBeginnAm() != null ? aufgabe.getBeginnAm() : aufgabe.getErstelltAm().toLocalDate();
        return Optional.of(new ZeitplanBalkenDTO(aufgabe, von.isAfter(bis) ? bis : von, bis));
    }

    public long dauer() {
        return ChronoUnit.DAYS.between(von, bis) + 1;
    }

    public boolean erledigt() {
        return aufgabe.getStatus() == AufgabenStatus.ABGESCHLOSSEN;
    }

    public boolean ueberfaellig() {
        return !erledigt() && bis.isBefore(LocalDate.now());
    }

    /** Offene Aufgaben, die vorher fertig sein müssten, es nach diesem Plan aber nicht sind. */
    public List<Aufgabe> konflikte() {
        if (erledigt()) return List.of();
        LocalDate start = aufgabe.getBeginnAm() != null ? aufgabe.getBeginnAm() : bis;
        return aufgabe.getBlockiertVon().stream()
                .filter(blocker -> blocker.getStatus() != AufgabenStatus.ABGESCHLOSSEN && blocker.getFaelligAm() != null)
                .filter(blocker -> start.isBefore(fruehestesEnde(blocker)))
                .toList();
    }

    private static LocalDate fruehestesEnde(Aufgabe offene) {
        LocalDate heute = LocalDate.now();
        return offene.getFaelligAm().isBefore(heute) ? heute : offene.getFaelligAm();
    }
}
