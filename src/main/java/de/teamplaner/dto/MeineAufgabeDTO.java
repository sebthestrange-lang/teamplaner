package de.teamplaner.dto;

import de.teamplaner.model.Aufgabe;

import java.util.List;

/**
 * Eine eigene offene Aufgabe mit ihren offenen Abhängigkeiten in beide Richtungen.
 *
 * @param wartetAuf    was vorher erledigt sein muss
 * @param wirdErwartet Aufgaben, die erst danach weitergehen können
 */
public record MeineAufgabeDTO(Aufgabe aufgabe, List<Aufgabe> wartetAuf, List<Aufgabe> wirdErwartet) {
}
