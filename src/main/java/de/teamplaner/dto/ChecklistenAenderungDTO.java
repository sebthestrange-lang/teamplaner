package de.teamplaner.dto;

/**
 * Änderung an einem Punkt der Checkliste; was null ist, bleibt, wie es war.
 *
 * @param stelle neue Position, von 0 an gezählt
 */
public record ChecklistenAenderungDTO(String inhalt, Boolean erledigt, Integer stelle) {
}
