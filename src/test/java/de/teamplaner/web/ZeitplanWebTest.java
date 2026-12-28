package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.AufgabeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class ZeitplanWebTest {

    private static final LocalDate HEUTE = LocalDate.now();

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private AufgabeRepository aufgaben;

    private Organisation organisation;
    private Testbrowser browser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, organisation));
    }

    private Aufgabe geplant(int beginn, int faellig) {
        return daten.aufgabe(organisation, a -> {
            a.setBeginnAm(HEUTE.plusDays(beginn));
            a.setFaelligAm(HEUTE.plusDays(faellig));
        });
    }

    private Aufgabe geladen(Aufgabe aufgabe) {
        return aufgaben.findById(aufgabe.getId()).orElseThrow();
    }

    /** Das öffnende Tag des Balkens, ohne Zeilenumbrüche. */
    private static String balken(String seite, Aufgabe aufgabe) {
        int stelle = seite.indexOf("id=\"balken-" + aufgabe.getId() + "\"");
        assertThat(stelle).as("Balken von " + aufgabe.getTitel()).isPositive();
        return seite.substring(seite.lastIndexOf('<', stelle), seite.indexOf('>', stelle)).replaceAll("\\s+", " ");
    }

    @Test
    void balken_kennenZeitraumAbhaengigkeitUndKonflikt() {
        Aufgabe zuerst = geplant(0, 4);
        Aufgabe danach = geplant(2, 8);
        danach.setBlockiertVon(Set.of(zuerst));
        aufgaben.save(danach);

        String seite = browser.hole("/zeitplan").text();

        assertThat(balken(seite, danach)).contains("beweglich", "data-von=\"" + HEUTE.plusDays(2) + "\"", "data-beginn=\"" + HEUTE.plusDays(2) + "\"",
                "data-faellig=\"" + HEUTE.plusDays(8) + "\"", "--dauer:7", "data-wartet-auf=\"" + zuerst.getId() + "\"",
                "data-konflikte=\"" + zuerst.getId() + "\"", "data-adresse=\"/aufgaben/" + danach.getId() + "/termin\"");
        assertThat(balken(seite, zuerst)).doesNotContain("data-wartet-auf", "data-konflikte", "ohne-beginn");
        assertThat(seite).contains("Konflikt: wartet noch auf „" + zuerst.getTitel() + "“");
    }

    @Test
    void ohneBeginn_istErkennbarUndErledigtesNichtMehrBeweglich() {
        Aufgabe ohneBeginn = daten.aufgabe(organisation, a -> a.setFaelligAm(HEUTE.plusDays(3)));
        Aufgabe erledigt = daten.aufgabe(organisation, a -> {
            a.setStatus(AufgabenStatus.ABGESCHLOSSEN);
            a.setAbgeschlossenAm(HEUTE.atStartOfDay());
        });

        String seite = browser.hole("/zeitplan").text();

        assertThat(balken(seite, ohneBeginn)).contains("ohne-beginn", "beweglich").doesNotContain("data-beginn");
        assertThat(balken(seite, erledigt)).contains("erledigt").doesNotContain("beweglich");
    }

    @Test
    void projekt_nenntFortschrittUndDieTageUeberDerFrist() {
        Projekt projekt = daten.projekt(organisation, p -> p.setFaelligAm(HEUTE.plusDays(5)));
        Aufgabe eine = geplant(0, 7);
        eine.setProjekt(projekt);
        aufgaben.save(eine);
        Aufgabe andere = geplant(0, 3);

        String gefiltert = browser.hole("/zeitplan?projektId=" + projekt.getId()).text();

        assertThat(gefiltert).contains(projekt.getName(), "Plan endet 2 Tage später", ">0/1</span>", eine.getTitel())
                .doesNotContain(andere.getTitel()).doesNotContain("Ohne Projekt");
        assertThat(browser.hole("/zeitplan").text()).contains(andere.getTitel(), "Ohne Projekt");
    }

    @Test
    void ohneTermin_stehtUnterDemPlanUndLaesstSichEinplanen() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> { });
        assertThat(browser.hole("/zeitplan").text()).contains("Keine Aufgaben mit Termin gefunden", "Noch nicht eingeplant", aufgabe.getTitel());

        assertThat(browser.sende("/aufgaben/" + aufgabe.getId() + "/termin", "beginnAm", HEUTE.toString(), "faelligAm", HEUTE.plusDays(2).toString()).status())
                .isEqualTo(204);

        String seite = browser.hole("/zeitplan").text();
        assertThat(balken(seite, aufgabe)).contains("--dauer:3");
        assertThat(seite).doesNotContain("Noch nicht eingeplant");
    }

    @Test
    void titel_mitHtml_erscheintAlsText() {
        Aufgabe aufgabe = daten.aufgabe(organisation, a -> {
            a.setTitel("<img src=x onerror=alert(1)> \"A\" & B");
            a.setFaelligAm(HEUTE);
        });

        String seite = browser.hole("/zeitplan").text();

        assertThat(seite).doesNotContain("<img src=x").contains("&lt;img src=x onerror=alert(1)&gt; &quot;A&quot; &amp; B</b>");
        assertThat(balken(seite, aufgabe)).contains("data-titel=\"&lt;img");
    }

    @Test
    void leser_siehtDenPlanAberKannNichtsVerschieben() {
        Aufgabe aufgabe = geplant(0, 4);
        daten.aufgabe(organisation, a -> { });
        Testbrowser leser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.LESER, organisation));

        String seite = leser.hole("/zeitplan").text();

        assertThat(balken(seite, aufgabe)).doesNotContain("beweglich");
        assertThat(seite).contains("Noch nicht eingeplant").doesNotContain("data-aendern", "Balken ziehen", "/aufgaben/neu");
        assertThat(leser.sende("/aufgaben/" + aufgabe.getId() + "/termin", "faelligAm", "2099-01-01").status()).isEqualTo(403);
        assertThat(geladen(aufgabe).getFaelligAm()).isEqualTo(HEUTE.plusDays(4));
    }

    @Test
    void formular_beginnNachDerFaelligkeit_wirdBeimFeldGemeldet() {
        String[] felder = {"titel", "Verdreht", "prioritaet", "MITTEL", "status", "OFFEN", "beginnAm", "2099-03-10", "faelligAm", "2099-03-01"};
        assertThat(browser.sende("/aufgaben", felder).text()).contains("Der Beginn darf nicht nach der Fälligkeit liegen", "value=\"2099-03-10\"");

        felder[9] = "2099-03-10";
        assertThat(browser.sende("/aufgaben", felder).status()).isEqualTo(302);

        assertThat(aufgaben.findAll()).filteredOn(a -> a.getTitel().equals("Verdreht")).singleElement()
                .extracting(Aufgabe::getBeginnAm, Aufgabe::getFaelligAm).containsOnly(LocalDate.of(2099, 3, 10));
    }

    @Test
    void bearbeiten_uebernimmtUndEntferntDenBeginn() {
        Aufgabe aufgabe = geplant(1, 4);
        String pfad = "/aufgaben/" + aufgabe.getId();
        String[] felder = {"titel", aufgabe.getTitel(), "prioritaet", "MITTEL", "status", "OFFEN", "faelligAm", "2099-01-09", "beginnAm", "2099-01-05"};
        assertThat(browser.hole(pfad + "/bearbeiten").text()).contains("value=\"" + HEUTE.plusDays(1) + "\"");

        browser.sende(pfad, felder);
        assertThat(geladen(aufgabe).getBeginnAm()).isEqualTo("2099-01-05");
        assertThat(browser.hole(pfad).text()).contains("05.01.2099", "09.01.2099");

        felder[9] = "";
        browser.sende(pfad, felder);
        assertThat(geladen(aufgabe).getBeginnAm()).isNull();
    }
}
