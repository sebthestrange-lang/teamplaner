package de.teamplaner.service;

import de.teamplaner.dto.SuchgruppeDTO;
import de.teamplaner.dto.SuchtrefferDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Tag;
import de.teamplaner.model.Team;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.ProjektStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

/** Durchsucht alle Bereiche auf einmal – für die Suchseite und die Schnellsuche. */
@Service
@RequiredArgsConstructor
public class SucheService {

    private final AufgabeService aufgabeService;
    private final TodoService todoService;
    private final ProjektService projektService;
    private final MitarbeiterService mitarbeiterService;
    private final TeamService teamService;
    private final TagService tagService;

    /** Nur Gruppen mit Treffern; Offenes steht vor Erledigtem, Treffer im Titel vor solchen in der Beschreibung. */
    @Transactional(readOnly = true)
    public List<SuchgruppeDTO> suchen(String text) {
        if (!StringUtils.hasText(text)) return List.of();
        Comparator<SuchtrefferDTO> reihenfolge = Comparator.comparing(SuchtrefferDTO::erledigt)
                .thenComparing(treffer -> !kommtVor(text, treffer.titel()))
                .thenComparing(SuchtrefferDTO::titel, String.CASE_INSENSITIVE_ORDER);
        return Stream.of(
                        gruppe("Aufgaben", "check2-square", aufgabeService.suchen(text), this::treffer),
                        gruppe("Projekte", "folder2-open", projektService.suchen(text), this::treffer),
                        gruppe("Mitarbeiter", "person-badge-fill", mitarbeiterService.suchen(text), this::treffer),
                        gruppe("Teams", "people-fill", mitNamen(teamService.alleTeams(), Team::getName, text),
                                team -> SuchtrefferDTO.ohneStatus(team.getName(), null, "/teams/" + team.getId())),
                        gruppe("Todos", "list-check", todoService.suchen(text), this::treffer),
                        gruppe("Tags", "tag-fill", mitNamen(tagService.alleTags(), Tag::getName, text),
                                tag -> SuchtrefferDTO.ohneStatus(tag.getName(), null, "/aufgaben?tagId=" + tag.getId())))
                .filter(gruppe -> !gruppe.treffer().isEmpty())
                .map(gruppe -> new SuchgruppeDTO(gruppe.titel(), gruppe.icon(), gruppe.treffer().stream().sorted(reihenfolge).toList()))
                .toList();
    }

    private static <T> SuchgruppeDTO gruppe(String titel, String icon, List<T> eintraege, Function<T, SuchtrefferDTO> umwandlung) {
        return new SuchgruppeDTO(titel, icon, eintraege.stream().map(umwandlung).toList());
    }

    private static <T> List<T> mitNamen(List<T> eintraege, Function<T, String> name, String text) {
        return eintraege.stream().filter(eintrag -> kommtVor(text, name.apply(eintrag))).toList();
    }

    private static boolean kommtVor(String text, String titel) {
        String klein = titel.toLowerCase(Locale.GERMAN);
        return Stream.of(text.strip().toLowerCase(Locale.GERMAN).split("\\s+")).allMatch(klein::contains);
    }

    private SuchtrefferDTO treffer(Aufgabe aufgabe) {
        AufgabenStatus status = aufgabe.getStatus();
        return new SuchtrefferDTO(aufgabe.getTitel(), aufgabe.getProjekt() == null ? null : aufgabe.getProjekt().getName(),
                "/aufgaben/" + aufgabe.getId(), status.getBezeichnung(), status.getBootstrapKlasse(), status == AufgabenStatus.ABGESCHLOSSEN);
    }

    private SuchtrefferDTO treffer(Projekt projekt) {
        ProjektStatus status = projekt.getStatus();
        return new SuchtrefferDTO(projekt.getName(), projekt.getBeschreibung(), "/projekte/" + projekt.getId(),
                status.getBezeichnung(), status.getBootstrapKlasse(), status == ProjektStatus.ABGESCHLOSSEN);
    }

    private SuchtrefferDTO treffer(Mitarbeiter mitarbeiter) {
        return SuchtrefferDTO.ohneStatus(mitarbeiter.getVollstaendigerName(), mitarbeiter.getRolle(), "/mitarbeiter/" + mitarbeiter.getId());
    }

    /** Todos haben keine eigene Seite, deshalb führt der Treffer in die gefilterte Liste. */
    private SuchtrefferDTO treffer(Todo todo) {
        String adresse = UriComponentsBuilder.fromPath("/todos").queryParam("suche", "{titel}").encode()
                .buildAndExpand(todo.getTitel()).toUriString();
        return new SuchtrefferDTO(todo.getTitel(), null, adresse, todo.isErledigt() ? "Erledigt" : "Offen",
                todo.isErledigt() ? "success" : "secondary", todo.isErledigt());
    }
}
