package de.teamplaner.dto;

import de.teamplaner.model.Mitarbeiter;

/** Ein Mitarbeiter und die Zahl seiner offenen Aufgaben. */
public record MitarbeiterAuslastungDTO(Mitarbeiter mitarbeiter, long offen) {
}
