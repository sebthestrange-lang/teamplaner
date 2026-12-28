package de.teamplaner.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class KurzwahlTest {

    private final List<String> woerter = new ArrayList<>();

    private static Kurzwahl<String> auswahl(char zeichen, String... namen) {
        return new Kurzwahl<>(zeichen, () -> List.of(namen), Function.identity());
    }

    private List<String> gefunden(String text, Kurzwahl<String> auswahl) {
        woerter.clear();
        woerter.addAll(List.of(text.split(" ")));
        return auswahl.entnehmen(woerter, 9);
    }

    private String rest() {
        return String.join(" ", woerter);
    }

    @Test
    void entnehmen_findetVornamenNachnamenUndAnfaengeOhneUmlauteUndGrossschreibung() {
        Kurzwahl<String> personen = auswahl('@', "Anna Müller", "Bernd Schmidt", "André Koch");

        assertThat(gefunden("Mail @anna senden", personen)).containsExactly("Anna Müller");
        assertThat(rest()).isEqualTo("Mail senden");
        assertThat(gefunden("@Mueller, Mail senden", personen)).containsExactly("Anna Müller");
        assertThat(gefunden("Mail senden @Schm @andre", personen)).containsExactly("Bernd Schmidt", "André Koch");
        assertThat(rest()).isEqualTo("Mail senden");
    }

    @Test
    void entnehmen_mehrdeutigerVorname_brauchtDenGanzenNamen() {
        Kurzwahl<String> personen = auswahl('@', "Anna Müller", "Anna Koch");

        assertThat(gefunden("Mail @Anna senden", personen)).isEmpty();
        assertThat(rest()).isEqualTo("Mail @Anna senden");
        assertThat(gefunden("Mail @Anna Koch senden", personen)).containsExactly("Anna Koch");
        assertThat(rest()).isEqualTo("Mail senden");
    }

    @Test
    void entnehmen_genauerName_gehtVorAehnlichem() {
        assertThat(gefunden("Layout #Design", auswahl('#', "Design System", "Design", "UX-Design"))).containsExactly("Design");
    }

    @Test
    void entnehmen_mehrwortigerName_verschlucktKeineFolgewoerter() {
        Kurzwahl<String> projekte = auswahl('+', "Umzug in die Cloud", "Relaunch");

        assertThat(gefunden("Server mieten +Umzug in 3 Tagen", projekte)).containsExactly("Umzug in die Cloud");
        assertThat(rest()).isEqualTo("Server mieten in 3 Tagen");
        assertThat(gefunden("+Umzug in die Cloud Server mieten", projekte)).containsExactly("Umzug in die Cloud");
        assertThat(rest()).isEqualTo("Server mieten");
    }

    @Test
    void entnehmen_zeichenOhneAngabe_bleibtTitel() {
        Kurzwahl<String> alles = auswahl('+', "Kuchen");

        for (String text : List.of("Kaffee + Kuchen", "C++ Kurs", "anna+Kuchen@example.org", "+++", "Unbekannt +Torte")) {
            assertThat(gefunden(text, alles)).isEmpty();
            assertThat(rest()).isEqualTo(text);
        }
    }

    @Test
    void entnehmen_hoechstzahl_laesstWeitereAngabenStehen() {
        woerter.addAll(List.of("Mail", "@Anna", "@Bernd"));

        assertThat(auswahl('@', "Anna", "Bernd").entnehmen(woerter, 1)).containsExactly("Anna");
        assertThat(rest()).isEqualTo("Mail @Bernd");
    }

    @Test
    void vorschlaege_passenZuJedemWortDesNamens() {
        Kurzwahl<String> projekte = auswahl('+', "Umzug in die Cloud", "Clubhaus", "Relaunch");

        assertThat(projekte.vorschlaege("cl")).containsExactly("+Umzug in die Cloud", "+Clubhaus");
        assertThat(projekte.vorschlaege("umzug in d")).containsExactly("+Umzug in die Cloud");
        assertThat(projekte.vorschlaege("")).hasSize(3);
        assertThat(projekte.vorschlaege("xyz")).isEmpty();
    }
}
