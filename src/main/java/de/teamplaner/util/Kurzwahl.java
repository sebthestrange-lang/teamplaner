package de.teamplaner.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Wählt in getippten Texten Einträge über Zeichen und Namen aus, z. B. „@Anna“ einen Mitarbeiter.
 * Großschreibung, Umlaute und Akzente spielen keine Rolle.
 */
public record Kurzwahl<T>(char zeichen, Supplier<List<T>> eintraege, Function<T, String> name) {

    private static final int HOECHSTENS_WOERTER = 6;
    private static final int HOECHSTENS_VORSCHLAEGE = 6;

    /** Von genau nach ungefähr; die erste Regel mit Treffern entscheidet. */
    private static final List<BiPredicate<String, String>> REGELN = List.of(
            String::equals,
            (name, gesucht) -> woerter(name).anyMatch(gesucht::equals),
            String::startsWith,
            (name, gesucht) -> woerter(name).anyMatch(wort -> wort.startsWith(gesucht)));

    /** Entfernt eindeutige Angaben aus den Wörtern und liefert die Einträge dazu; alles andere bleibt stehen. */
    public List<T> entnehmen(List<String> woerter, int hoechstens) {
        List<T> gefunden = new ArrayList<>();
        if (woerter.stream().noneMatch(this::istAngabe)) return gefunden;
        List<T> alle = eintraege.get();
        int stelle = 0;
        while (stelle < woerter.size() && gefunden.size() < hoechstens) {
            Optional<T> eintrag = istAngabe(woerter.get(stelle))
                    ? abAnfang(woerter.subList(stelle, woerter.size()), alle)
                    : Optional.empty();
            eintrag.ifPresent(gefunden::add);
            if (eintrag.isEmpty()) stelle++;
        }
        return gefunden;
    }

    private boolean istAngabe(String wort) {
        return wort.length() > 1 && wort.charAt(0) == zeichen && Character.isLetterOrDigit(wort.charAt(1));
    }

    /** Mehrere Wörter nur als ganzer Name: „+Umzug in 3 Tagen“ meint nicht das Projekt „Umzug in die Cloud“. */
    private Optional<T> abAnfang(List<String> woerter, List<T> alle) {
        for (int laenge = Math.min(HOECHSTENS_WOERTER, woerter.size()); laenge > 0; laenge--) {
            List<String> abschnitt = woerter.subList(0, laenge);
            String gesucht = vereinfacht(String.join(" ", abschnitt).substring(1).replaceAll("[,;.:!?]+$", ""));
            Optional<T> eintrag = eindeutig(gesucht, alle, laenge == 1 ? REGELN : REGELN.subList(0, 1));
            if (eintrag.isPresent()) {
                abschnitt.clear();
                return eintrag;
            }
        }
        return Optional.empty();
    }

    private Optional<T> eindeutig(String gesucht, List<T> alle, List<BiPredicate<String, String>> regeln) {
        return regeln.stream()
                .map(regel -> alle.stream().filter(eintrag -> regel.test(vereinfacht(name.apply(eintrag)), gesucht)).toList())
                .filter(treffer -> !treffer.isEmpty())
                .findFirst()
                .filter(treffer -> treffer.size() == 1)
                .map(treffer -> treffer.get(0));
    }

    /** Namen zum Vervollständigen einer angefangenen Angabe, jeweils mit dem Zeichen davor. */
    public List<String> vorschlaege(String anfang) {
        String gesucht = vereinfacht(anfang);
        return eintraege.get().stream().map(name)
                .filter(name -> REGELN.stream().anyMatch(regel -> regel.test(vereinfacht(name), gesucht)))
                .limit(HOECHSTENS_VORSCHLAEGE)
                .map(name -> zeichen + name)
                .toList();
    }

    private static Stream<String> woerter(String name) {
        return Arrays.stream(name.split("[\\s-]+"));
    }

    private static String vereinfacht(String text) {
        String klein = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.GERMAN)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
        return Normalizer.normalize(klein, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
