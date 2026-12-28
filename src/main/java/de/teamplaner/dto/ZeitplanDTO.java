package de.teamplaner.dto;

import de.teamplaner.model.Aufgabe;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.List;
import java.util.Locale;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * Balken und Zeitachse; alle Positionen sind ganze Tage ab dem Beginn.
 *
 * @param beginn     erster dargestellter Tag, ein Montag
 * @param ende       letzter dargestellter Tag, ein Sonntag
 * @param ohneTermin offene Aufgaben, die mangels Fälligkeit keinen Balken haben
 */
public record ZeitplanDTO(LocalDate beginn, LocalDate ende, List<ZeitplanGruppeDTO> gruppen, List<Aufgabe> ohneTermin) {

    private static final DateTimeFormatter MONATSNAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN);

    /** Beschriftetes Stück der Zeitachse. */
    public record Abschnitt(String text, long von, long dauer) {
    }

    public long tage() {
        return ChronoUnit.DAYS.between(beginn, ende) + 1;
    }

    /** Position des Tages auf der Achse; was außerhalb liegt, rückt an ihren Rand. */
    public long position(LocalDate tag) {
        return Math.max(0, Math.min(tage() - 1, ChronoUnit.DAYS.between(beginn, tag)));
    }

    /** Sichtbare Länge eines Zeitraums, beide Tage eingeschlossen. */
    public long laenge(LocalDate von, LocalDate bis) {
        return position(bis) - position(von) + 1;
    }

    public boolean zeigt(LocalDate tag) {
        return !tag.isBefore(beginn) && !tag.isAfter(ende);
    }

    public List<Abschnitt> monate() {
        return Stream.iterate(YearMonth.from(beginn), monat -> !monat.atDay(1).isAfter(ende), monat -> monat.plusMonths(1))
                .map(monat -> new Abschnitt(monat.format(MONATSNAME), position(monat.atDay(1)), laenge(monat.atDay(1), monat.atEndOfMonth())))
                .toList();
    }

    public List<Abschnitt> wochen() {
        return LongStream.range(0, tage() / 7)
                .mapToObj(woche -> new Abschnitt("KW " + beginn.plusWeeks(woche).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), woche * 7, 7))
                .toList();
    }

    public List<LocalDate> einzelneTage() {
        return beginn.datesUntil(ende.plusDays(1)).toList();
    }
}
