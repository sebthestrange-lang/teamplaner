package de.teamplaner.service;

import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Tag;
import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Prioritaet;
import de.teamplaner.model.enums.TodoWiederholung;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SchnelleingabeServiceTest {

    @Mock private AufgabeService aufgabeService;
    @Mock private TodoService todoService;
    @Mock private MitarbeiterService mitarbeiterService;
    @Mock private ProjektService projektService;
    @Mock private TagService tagService;
    @Mock private BenutzerService benutzerService;
    @InjectMocks private SchnelleingabeService service;

    private final Mitarbeiter anna = Mitarbeiter.builder().id(1L).vorname("Anna").nachname("Müller").build();
    private final Mitarbeiter andreas = Mitarbeiter.builder().id(2L).vorname("Andreas").nachname("Koch").build();
    private final Projekt relaunch = Projekt.builder().id(3L).name("Relaunch").build();
    private final Tag kunde = Tag.builder().id(4L).name("Kunde").build();
    private final Tag eilig = Tag.builder().id(5L).name("Eilig").build();

    @BeforeEach
    void vorbereiten() {
        when(mitarbeiterService.alleMitarbeiter()).thenReturn(List.of(andreas, anna));
        when(projektService.alleProjekte()).thenReturn(List.of(relaunch));
        when(tagService.alleTags()).thenReturn(List.of(eilig, kunde));
        when(aufgabeService.speichern(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
        when(todoService.speichern(any())).thenAnswer(aufruf -> aufruf.getArgument(0));
    }

    private Aufgabe aufgabe(String text) {
        return service.anlegen(Aufgabe.builder().titel(text).build());
    }

    private Todo todo(String text) {
        return service.anlegen(Todo.builder().titel(text).build());
    }

    @Test
    void aufgabe_alleAngabenInBeliebigerReihenfolge_fuellenDieFelder() {
        Aufgabe neu = aufgabe("#kunde Angebot !hoch schreiben @Anna morgen +relaunch #Eilig");

        assertThat(neu.getTitel()).isEqualTo("Angebot schreiben");
        assertThat(neu.getFaelligAm()).isEqualTo(LocalDate.now().plusDays(1));
        assertThat(neu.getPrioritaet()).isEqualTo(Prioritaet.HOCH);
        assertThat(neu.getMitarbeiter()).isEqualTo(anna);
        assertThat(neu.getProjekt()).isEqualTo(relaunch);
        assertThat(neu.getTags()).containsExactlyInAnyOrder(kunde, eilig);
        assertThat(neu.getStatus()).isEqualTo(AufgabenStatus.OFFEN);
    }

    @Test
    void aufgabe_ohneAngaben_bekommtMittlerePrioritaetUndLaedtKeineListen() {
        Aufgabe neu = aufgabe("  Kaffee   kochen ");

        assertThat(neu.getTitel()).isEqualTo("Kaffee kochen");
        assertThat(neu.getPrioritaet()).isEqualTo(Prioritaet.MITTEL);
        assertThat(neu.getFaelligAm()).isNull();
        verifyNoInteractions(mitarbeiterService, projektService, tagService);
    }

    @Test
    void aufgabe_vorgabenBleiben_wennDerTextNichtsAnderesSagt() {
        Aufgabe ohne = service.deuten(Aufgabe.builder().titel("Kaffee").mitarbeiter(andreas).build());
        Aufgabe mit = service.deuten(Aufgabe.builder().titel("Kaffee @Anna").mitarbeiter(andreas).build());

        assertThat(ohne.getMitarbeiter()).isEqualTo(andreas);
        assertThat(mit.getMitarbeiter()).isEqualTo(anna);
    }

    @Test
    void aufgabe_nurAngabenOhneTitel_behaeltDenTextAlsTitel() {
        Aufgabe neu = aufgabe("@Anna !hoch");

        assertThat(neu.getTitel()).isEqualTo("@Anna !hoch");
        assertThat(neu.getMitarbeiter()).isNull();
    }

    @Test
    void unklareAngaben_nenntUnbekanntesUndMehrdeutiges() {
        Aufgabe gedeutet = service.deuten(Aufgabe.builder().titel("Mail @An an @Xaver wegen #4711 & C++ @Anna").build());

        assertThat(gedeutet.getMitarbeiter()).isEqualTo(anna);
        assertThat(service.unklareAngaben(gedeutet)).containsExactly("@An", "@Xaver");
    }

    @Test
    void vorschlaege_nurFuerDieAngefangeneAngabeAmEnde() {
        assertThat(service.vorschlaegeFuerAufgabe("Mail @An")).containsExactly("@Andreas Koch", "@Anna Müller");
        assertThat(service.vorschlaegeFuerAufgabe("Mail @anna m")).containsExactly("@Anna Müller");
        assertThat(service.vorschlaegeFuerAufgabe("#")).containsExactly("#Eilig", "#Kunde");
        assertThat(service.vorschlaegeFuerAufgabe("Mail !")).containsExactly("!Niedrig", "!Mittel", "!Hoch", "!Kritisch");
        assertThat(service.vorschlaegeFuerAufgabe("Mail +re")).containsExactly("+Relaunch");

        for (String text : List.of("Mail @Anna Müller", "Mail @An senden", "Mail", "anna@", "Kaffee + Kuchen", "")) {
            assertThat(service.vorschlaegeFuerAufgabe(text)).as(text).isEmpty();
        }
    }

    @Test
    void todo_mitWiederholungUndPrioritaet_laesstAndereZeichenImTitel() {
        Todo neu = todo("Backup prüfen täglich !kritisch @Anna #7");

        assertThat(neu.getTitel()).isEqualTo("Backup prüfen @Anna #7");
        assertThat(neu.getWiederholung()).isEqualTo(TodoWiederholung.TAEGLICH);
        assertThat(neu.getFaelligAm()).isEqualTo(LocalDate.now());
        assertThat(neu.getPrioritaet()).isEqualTo(1);
    }

    @Test
    void todo_prioritaetAlsZahlOderWort() {
        assertThat(todo("Müll !2").getPrioritaet()).isEqualTo(2);
        assertThat(todo("Müll !niedrig").getPrioritaet()).isEqualTo(4);
        assertThat(todo("Müll").getPrioritaet()).isEqualTo(Todo.STANDARD_PRIORITAET);
        assertThat(todo("Achtung!").getTitel()).isEqualTo("Achtung!");
    }

    @Test
    void aufgabe_mitIch_meintDenVerknuepftenMitarbeiter() {
        when(benutzerService.aktuellerBenutzer()).thenReturn(Benutzer.builder().mitarbeiter(anna).build());

        assertThat(aufgabe("Angebot @Ich morgen")).extracting(Aufgabe::getTitel, Aufgabe::getMitarbeiter).containsExactly("Angebot", anna);
    }

    @Test
    void aufgabe_mitIchOhneVerknuepfung_laesstDieAngabeStehen() {
        when(benutzerService.aktuellerBenutzer()).thenReturn(new Benutzer());

        assertThat(aufgabe("Angebot @ich")).extracting(Aufgabe::getTitel, Aufgabe::getMitarbeiter).containsExactly("Angebot @ich", null);
    }
}
