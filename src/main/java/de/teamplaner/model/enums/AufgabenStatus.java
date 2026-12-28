package de.teamplaner.model.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AufgabenStatus {
    OFFEN("Offen", "secondary", "circle"),
    IN_BEARBEITUNG("In Bearbeitung", "primary", "arrow-repeat"),
    ABGESCHLOSSEN("Abgeschlossen", "success", "check-circle");

    private final String bezeichnung;
    private final String bootstrapKlasse;
    private final String bootstrapIcon;
}
