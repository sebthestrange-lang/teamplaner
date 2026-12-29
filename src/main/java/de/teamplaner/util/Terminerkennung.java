package de.teamplaner.util;

import de.teamplaner.model.enums.TodoWiederholung;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Liest Termine aus getippten Texten: „morgen“, „am Freitag“, „nächste Woche“, „in 3 Tagen“, „bis 15.1.“.
 * Bewusst zurückhaltend: nur am Anfang, am Ende oder nach „bis“, damit „Plan für morgen“ ein Titel bleibt.
 */
public final class Terminerkennung {

    /**
     * @param text  Text ohne die erkannte Angabe
     * @param datum erkannter Termin oder null
     */
    public record Fund(String text, LocalDate datum, TodoWiederholung wiederholung) {
    }

    private static final List<String> WOCHENTAGE =
            List.of("montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag", "sonntag");
    private static final List<String> MONATE = List.of("januar", "februar", "märz", "april", "mai", "juni",
            "juli", "august", "september", "oktober", "november", "dezember");
    private static final String WOCHENTAG = String.join("|", WOCHENTAGE);

    private static final String TERMIN = "(?:(?<wort>heute|morgen|(?:ü|ue)bermorgen|n(?:ä|ae)chsten monat|monatsende|ende des monats)"
            + "|n(?:ä|ae)chste (?<woche>woche)(?: (?<tagDerWoche>" + WOCHENTAG + "))?"
            + "|(?:(?:diesen|kommenden|n(?:ä|ae)chsten) )?(?<wochentag>" + WOCHENTAG + ")"
            + "|in (?<anzahl>\\d{1,3}|einem|einer) (?<einheit>tag|woche|monat)(?:e?n)?"
            + "|(?<tag>\\d{1,2})\\.(?: ?(?<monat>\\d{1,2})\\.| (?<monatsname>" + String.join("|", MONATE) + "|maerz))"
            + "(?: ?(?<jahr>20\\d{2})|(?<kurzjahr>\\d{2}))?"
            + "|(?<iso>20\\d{2}-\\d{2}-\\d{2}))";
    /** Begrenzt, weil Java unbegrenzte Gruppen rekursiv prüft und bei sehr langen Texten abbricht. */
    private static final String BINDEWORT = "(?:(?:bis|zum|am|sp(?:ä|ae)testens|f(?:ä|ae)llig) ){0,4}";
    /** Uhrzeiten kennt die App nicht; sie bleiben im Titel, verdecken aber den Termin davor nicht. */
    private static final String UHRZEIT = "(?:(?:um|ab|gegen) \\d{1,2}(?:[:.]\\d{2})?(?: uhr)?|\\d{1,2}:\\d{2}(?: uhr)?"
            + "|\\d{1,2}(?:\\.\\d{2})? uhr|fr(?:ü|ue)h|vormittag|mittag|nachmittag|abend)";

    private static final List<Pattern> FUNDSTELLEN = List.of(
            muster("(?<davor>.*?\\S) " + BINDEWORT + TERMIN + "(?<danach>(?: " + UHRZEIT + ")?)"),
            muster("(?<davor>)" + BINDEWORT + TERMIN + "[:,]? (?<danach>\\S.*)"),
            muster("(?<davor>.*?\\S) bis (?:zum |am )?" + TERMIN + " (?<danach>\\S.*)"));

    /** Hier gehört der Tag zum Inhalt: „Plan für morgen“, „von Montag bis Freitag“, „Freitag der 13.“ */
    private static final Pattern INHALT_DAVOR = muster("(?:.* )?(?:f(?:ü|ue)r|von|vom|seit|ab|nach|vor|zwischen|statt|als"
            + "|jede[mnrs]?|guten|und|oder|de[mnrs]|die|das|[-–/&]|" + TERMIN + ")");
    private static final Pattern INHALT_DANACH = muster("(?:bis|und|oder|de[mnr]|ist|war|[-–/&]) .*");

    private static final Pattern WIEDERHOLUNG = muster("(?<davor>|.*\\s)(?:(?<taeglich>t(?:ä|ae)glich|jeden tag)"
            + "|(?<woechentlich>w(?:ö|oe)chentlich|jede woche)|(?<monatlich>monatlich|jeden monat)"
            + "|jeden (?<wochentag>" + WOCHENTAG + "))(?<danach>|[\\s:,].*)");

    private Terminerkennung() {}

    private static Pattern muster(String ausdruck) {
        return Pattern.compile(ausdruck, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** Sucht einen einzelnen Termin. Vergangenes und unmögliche Tage wie der 31.2. bleiben Text. */
    public static Fund einmalig(String text, LocalDate heute) {
        String zeile = text.strip().replaceAll("\\s+", " ");
        return FUNDSTELLEN.stream()
                .flatMap(muster -> suchen(muster, zeile, heute).stream())
                .findFirst()
                .orElse(new Fund(zeile, null, TodoWiederholung.KEINE));
    }

    /** Versteht zusätzlich „täglich“, „jede Woche“ oder „jeden Freitag“; ohne eigenen Termin beginnt die Reihe heute. */
    public static Fund auchWiederkehrend(String text, LocalDate heute) {
        Matcher treffer = WIEDERHOLUNG.matcher(text.strip());
        if (!treffer.matches()) return einmalig(text, heute);
        if (treffer.group("wochentag") != null) {
            LocalDate erster = heute.with(TemporalAdjusters.nextOrSame(wochentag(treffer.group("wochentag"))));
            return new Fund(zusammengefuegt(treffer), erster, TodoWiederholung.WOECHENTLICH);
        }
        Fund rest = einmalig(zusammengefuegt(treffer), heute);
        TodoWiederholung wiederholung = treffer.group("taeglich") != null ? TodoWiederholung.TAEGLICH
                : treffer.group("monatlich") != null ? TodoWiederholung.MONATLICH : TodoWiederholung.WOECHENTLICH;
        return new Fund(rest.text(), rest.datum() != null ? rest.datum() : heute, wiederholung);
    }

    private static Optional<Fund> suchen(Pattern muster, String text, LocalDate heute) {
        Matcher treffer = muster.matcher(text);
        if (!treffer.matches()
                || INHALT_DAVOR.matcher(treffer.group("davor")).matches()
                || INHALT_DANACH.matcher(treffer.group("danach")).matches()) {
            return Optional.empty();
        }
        return datum(treffer, heute).map(datum -> new Fund(zusammengefuegt(treffer), datum, TodoWiederholung.KEINE));
    }

    private static String zusammengefuegt(Matcher treffer) {
        String davor = treffer.group("davor").strip().replaceAll("[\\s,;:–-]+$", "");
        String danach = treffer.group("danach").strip().replaceAll("^[\\s,;:–-]+", "");
        return (davor + " " + danach).strip();
    }

    private static Optional<LocalDate> datum(Matcher treffer, LocalDate heute) {
        if (treffer.group("wort") != null) return Optional.of(wort(treffer.group("wort"), heute));
        if (treffer.group("woche") != null) return Optional.of(naechsteWoche(treffer.group("tagDerWoche"), heute));
        if (treffer.group("wochentag") != null) {
            return Optional.of(heute.with(TemporalAdjusters.next(wochentag(treffer.group("wochentag")))));
        }
        if (treffer.group("einheit") != null) return Optional.of(inZukunft(treffer, heute));
        try {
            return Optional.of(kalendertag(treffer, heute)).filter(tag -> !tag.isBefore(heute));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    private static LocalDate wort(String wort, LocalDate heute) {
        String klein = klein(wort);
        if (klein.equals("heute")) return heute;
        if (klein.equals("morgen")) return heute.plusDays(1);
        if (klein.endsWith("bermorgen")) return heute.plusDays(2);
        if (klein.endsWith("chsten monat")) return heute.with(TemporalAdjusters.firstDayOfNextMonth());
        return heute.with(TemporalAdjusters.lastDayOfMonth());
    }

    private static LocalDate naechsteWoche(String tag, LocalDate heute) {
        LocalDate montag = heute.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        return tag == null ? montag : montag.with(TemporalAdjusters.nextOrSame(wochentag(tag)));
    }

    private static LocalDate inZukunft(Matcher treffer, LocalDate heute) {
        String anzahl = treffer.group("anzahl");
        int menge = Character.isDigit(anzahl.charAt(0)) ? Integer.parseInt(anzahl) : 1;
        return switch (klein(treffer.group("einheit"))) {
            case "tag" -> heute.plusDays(menge);
            case "woche" -> heute.plusWeeks(menge);
            default -> heute.plusMonths(menge);
        };
    }

    /** Ohne Jahreszahl ist der nächste solche Tag gemeint. */
    private static LocalDate kalendertag(Matcher treffer, LocalDate heute) {
        if (treffer.group("iso") != null) return LocalDate.parse(treffer.group("iso"));
        MonthDay tag = MonthDay.of(monat(treffer), Integer.parseInt(treffer.group("tag")));
        String jahr = Stream.of("jahr", "kurzjahr").map(treffer::group).filter(gruppe -> gruppe != null).findFirst().orElse(null);
        if (jahr != null) {
            int zahl = Integer.parseInt(jahr);
            return LocalDate.of(zahl < 100 ? 2000 + zahl : zahl, tag.getMonth(), tag.getDayOfMonth());
        }
        LocalDate diesesJahr = tag.atYear(heute.getYear());
        return diesesJahr.isBefore(heute) ? tag.atYear(heute.getYear() + 1) : diesesJahr;
    }

    private static int monat(Matcher treffer) {
        if (treffer.group("monat") != null) return Integer.parseInt(treffer.group("monat"));
        return MONATE.indexOf(klein(treffer.group("monatsname")).replace("ae", "ä")) + 1;
    }

    private static DayOfWeek wochentag(String name) {
        return DayOfWeek.of(WOCHENTAGE.indexOf(klein(name)) + 1);
    }

    private static String klein(String text) {
        return text.toLowerCase(Locale.GERMAN);
    }
}
