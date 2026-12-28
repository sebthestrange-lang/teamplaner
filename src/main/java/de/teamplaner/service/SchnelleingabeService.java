package de.teamplaner.service;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Tag;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.util.Kurzwahl;
import de.teamplaner.util.Terminerkennung;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Macht aus einer Zeile wie „Angebot schreiben morgen !hoch @Anna #Design +Relaunch“ eine Aufgabe oder ein Todo. */
@Service
@RequiredArgsConstructor
public class SchnelleingabeService {

    private static final Pattern ANGEFANGENE_ANGABE = Pattern.compile("(?:.*\\s)?([!@#+])(|\\S[^!@#+]*)");
    private static final Pattern ANGABE = Pattern.compile("[!@#+]\\p{L}.*");
    private static final String ICH = "@ich";

    /** Todos haben Zahlen statt Stufen: 1 ist am wichtigsten. */
    private static final List<String> TODO_PRIORITAETEN = List.of("Kritisch", "Hoch", "Mittel", "Niedrig", "Unwichtig");

    private final AufgabeService aufgabeService;
    private final TodoService todoService;
    private final MitarbeiterService mitarbeiterService;
    private final ProjektService projektService;
    private final TagService tagService;
    private final BenutzerService benutzerService;

    private Kurzwahl<Prioritaet> prioritaeten() {
        return new Kurzwahl<>('!', () -> List.of(Prioritaet.values()), Prioritaet::getBezeichnung);
    }

    private Kurzwahl<Mitarbeiter> mitarbeiter() {
        return new Kurzwahl<>('@', mitarbeiterService::alleMitarbeiter, Mitarbeiter::getVollstaendigerName);
    }

    private Kurzwahl<Tag> tags() {
        return new Kurzwahl<>('#', tagService::alleTags, Tag::getName);
    }

    private Kurzwahl<Projekt> projekte() {
        return new Kurzwahl<>('+', projektService::alleProjekte, Projekt::getName);
    }

    /** Überträgt Angaben aus dem Titel in die Felder. Bliebe dabei kein Titel übrig, ändert sich nichts. */
    public Aufgabe deuten(Aufgabe eingabe) {
        List<String> woerter = woerter(eingabe.getTitel());
        Optional<Prioritaet> prioritaet = prioritaeten().entnehmen(woerter, 1).stream().findFirst();
        Optional<Mitarbeiter> mitarbeiter = mitarbeiter().entnehmen(woerter, 1).stream().findFirst()
                .or(() -> ichSelbst(woerter));
        Optional<Projekt> projekt = projekte().entnehmen(woerter, 1).stream().findFirst();
        List<Tag> tags = tags().entnehmen(woerter, woerter.size());
        Terminerkennung.Fund fund = Terminerkennung.einmalig(String.join(" ", woerter), LocalDate.now());
        if (fund.text().isBlank()) return eingabe;

        eingabe.setTitel(fund.text());
        Optional.ofNullable(fund.datum()).ifPresent(eingabe::setFaelligAm);
        prioritaet.ifPresent(eingabe::setPrioritaet);
        mitarbeiter.ifPresent(eingabe::setMitarbeiter);
        projekt.ifPresent(eingabe::setProjekt);
        eingabe.getTags().addAll(tags);
        return eingabe;
    }

    /** „@ich“ meint den Mitarbeiter, mit dem das eigene Konto verbunden ist. */
    private Optional<Mitarbeiter> ichSelbst(List<String> woerter) {
        if (woerter.stream().noneMatch(ICH::equalsIgnoreCase)) return Optional.empty();
        Optional<Mitarbeiter> ich = Optional.ofNullable(benutzerService.aktuellerBenutzer().getMitarbeiter());
        ich.ifPresent(gefunden -> woerter.removeIf(ICH::equalsIgnoreCase));
        return ich;
    }

    /** Wie bei Aufgaben, aber mit Wiederholungen wie „jeden Montag“ und ohne Mitarbeiter, Tags und Projekte. */
    public Todo deuten(Todo eingabe) {
        List<String> woerter = woerter(eingabe.getTitel());
        Optional<Integer> prioritaet = todoPrioritaeten().entnehmen(woerter, 1).stream().findFirst();
        Terminerkennung.Fund fund = Terminerkennung.auchWiederkehrend(String.join(" ", woerter), LocalDate.now());
        if (fund.text().isBlank()) return eingabe;

        eingabe.setTitel(fund.text());
        eingabe.setWiederholung(fund.wiederholung());
        Optional.ofNullable(fund.datum()).ifPresent(eingabe::setFaelligAm);
        prioritaet.ifPresent(eingabe::setPrioritaet);
        return eingabe;
    }

    private Kurzwahl<Integer> todoPrioritaeten() {
        return new Kurzwahl<>('!', () -> List.of(1, 2, 3, 4, 5), stufe -> TODO_PRIORITAETEN.get(stufe - 1) + " " + stufe);
    }

    private static List<String> woerter(String text) {
        return new ArrayList<>(List.of(text.strip().split("\\s+")));
    }

    @Transactional
    public Aufgabe anlegen(Aufgabe eingabe) {
        Aufgabe aufgabe = deuten(eingabe);
        aufgabe.setStatus(AufgabenStatus.OFFEN);
        if (aufgabe.getPrioritaet() == null) {
            aufgabe.setPrioritaet(Prioritaet.MITTEL);
        }
        return aufgabeService.speichern(aufgabe);
    }

    @Transactional
    public Todo anlegen(Todo eingabe) {
        return todoService.speichern(deuten(eingabe));
    }

    /** Namen, mit denen sich eine angefangene Angabe am Ende des Textes vervollständigen lässt. */
    public List<String> vorschlaegeFuerAufgabe(String text) {
        Matcher angefangen = ANGEFANGENE_ANGABE.matcher(text);
        if (!angefangen.matches()) return List.of();
        String anfang = angefangen.group(2);
        List<String> vorschlaege = switch (angefangen.group(1)) {
            case "!" -> prioritaeten().vorschlaege(anfang);
            case "@" -> mitarbeiter().vorschlaege(anfang);
            case "#" -> tags().vorschlaege(anfang);
            default -> projekte().vorschlaege(anfang);
        };
        return vorschlaege.stream().filter(name -> !name.substring(1).equalsIgnoreCase(anfang)).toList();
    }

    /** Angaben, die im Titel stehen geblieben sind, weil sie niemanden oder mehrere meinen. */
    public List<String> unklareAngaben(Aufgabe gedeutet) {
        return woerter(gedeutet.getTitel()).stream().filter(wort -> ANGABE.matcher(wort).matches()).toList();
    }
}
