package de.teamplaner.dto;

/**
 * @param detail       Zusatz wie das Projekt einer Aufgabe oder null
 * @param status       Text des Status-Badges oder null
 * @param statusKlasse Bootstrap-Farbe des Badges
 * @param erledigt     abgeschlossene Einträge stehen am Ende
 */
public record SuchtrefferDTO(String titel, String detail, String adresse, String status, String statusKlasse, boolean erledigt) {

    public static SuchtrefferDTO ohneStatus(String titel, String detail, String adresse) {
        return new SuchtrefferDTO(titel, detail, adresse, null, null, false);
    }
}
