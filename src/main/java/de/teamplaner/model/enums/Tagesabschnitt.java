package de.teamplaner.model.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;

/** Einteilung der eigenen Aufgaben auf der Seite „Mein Tag“. */
@Getter
@RequiredArgsConstructor
public enum Tagesabschnitt {
    UEBERFAELLIG("Überfällig", "exclamation-triangle", "danger"),
    HEUTE("Heute", "sun", "warning"),
    DEMNAECHST("In den nächsten 7 Tagen", "calendar-week", "primary"),
    SPAETER("Später", "calendar3", "secondary"),
    OHNE_TERMIN("Ohne Termin", "inbox", "secondary");

    private static final int TAGE_DEMNAECHST = 7;

    private final String bezeichnung;
    private final String bootstrapIcon;
    private final String bootstrapKlasse;

    public static Tagesabschnitt fuer(LocalDate faelligAm, LocalDate heute) {
        if (faelligAm == null) return OHNE_TERMIN;
        if (faelligAm.isBefore(heute)) return UEBERFAELLIG;
        if (faelligAm.isEqual(heute)) return HEUTE;
        return faelligAm.isAfter(heute.plusDays(TAGE_DEMNAECHST)) ? SPAETER : DEMNAECHST;
    }

    /** Diese Aufgaben zählen zum heutigen Pensum. */
    public boolean istHeuteDran() {
        return this == UEBERFAELLIG || this == HEUTE;
    }
}
