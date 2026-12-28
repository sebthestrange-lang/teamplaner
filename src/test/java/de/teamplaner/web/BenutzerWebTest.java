package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.BenutzerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import static org.assertj.core.api.Assertions.assertThat;

/** Benutzerverwaltung und eigenes Profil – einschließlich der Wirkung auf bereits laufende Sitzungen. */
@Integrationstest
class BenutzerWebTest {

    private static final String NEUES_PASSWORT = "noch-geheimer-456";

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;
    @Autowired private BenutzerRepository benutzer;

    private Organisation organisation;
    private Benutzer admin;
    private Testbrowser adminBrowser;

    @BeforeEach
    void vorbereiten() {
        organisation = daten.organisation();
        admin = daten.benutzer(Rolle.ADMIN, organisation);
        adminBrowser = Testbrowser.angemeldet(port, admin);
    }

    private Testbrowser.Antwort aendere(Benutzer ziel, String rolle, boolean aktiv) {
        return adminBrowser.sende("/benutzer/" + ziel.getId(), "benutzername", ziel.getBenutzername(),
                "anzeigename", ziel.getAnzeigename(), "rolle", rolle, "aktiv", String.valueOf(aktiv));
    }

    @Test
    void anlegen_mitFehlern_nenntSieAmFeld() {
        String seite = adminBrowser.sende("/benutzer", "benutzername", admin.getBenutzername(), "anzeigename", "Neu",
                "rolle", "LESER", "passwort", "kurz", "passwortBestaetigung", "kurz").text();

        assertThat(seite).contains("Dieser Benutzername ist bereits vergeben.", "Bitte eine Organisation auswählen.",
                "Das Passwort muss mindestens 8 Zeichen haben.");
    }

    @Test
    void anlegen_neuerBenutzer_kannSichAnmelden() {
        String name = Testdaten.name("neu");

        adminBrowser.sende("/benutzer", "benutzername", name, "anzeigename", "Neu", "rolle", "MANAGER", "aktiv", "true",
                "organisationId", organisation.getId().toString(), "passwort", NEUES_PASSWORT, "passwortBestaetigung", NEUES_PASSWORT);

        assertThat(new Testbrowser(port).anmelden(name, NEUES_PASSWORT).ziel()).isEqualTo("/");
    }

    @Test
    void deaktivieren_beendetLaufendeSitzungUndSperrtDieAnmeldung() {
        Benutzer leser = daten.benutzer(Rolle.LESER, organisation);
        Testbrowser leserBrowser = Testbrowser.angemeldet(port, leser);

        aendere(leser, "LESER", false);

        assertThat(leserBrowser.hole("/aufgaben").ziel()).isEqualTo("/login?beendet");
        assertThat(leserBrowser.hole("/login?beendet").text()).contains("Die Sitzung wurde beendet");
        assertThat(leserBrowser.anmelden(leser.getBenutzername(), Testdaten.PASSWORT).ziel()).isEqualTo("/login?error");
    }

    @Test
    void herabstufen_wirktSofort() {
        Benutzer manager = daten.benutzer(Rolle.MANAGER, organisation);
        Testbrowser managerBrowser = Testbrowser.angemeldet(port, manager);
        assertThat(managerBrowser.hole("/teams/neu").status()).isEqualTo(200);

        aendere(manager, "LESER", true);

        assertThat(managerBrowser.hole("/teams/neu").ziel()).isEqualTo("/login?beendet");
        managerBrowser.anmelden(manager.getBenutzername(), Testdaten.PASSWORT);
        assertThat(managerBrowser.hole("/teams/neu").status()).isEqualTo(403);
    }

    @Test
    void anzeigenameAendern_laesstDieSitzungLaufen() {
        Benutzer leser = daten.benutzer(Rolle.LESER, organisation);
        Testbrowser leserBrowser = Testbrowser.angemeldet(port, leser);
        leser.setAnzeigename("Umbenannt");

        aendere(leser, "LESER", true);

        assertThat(leserBrowser.hole("/profil").text()).contains("Umbenannt");
    }

    @Test
    void eigenerZugang_istVorAussperrenGeschuetzt() {
        assertThat(aendere(admin, "ADMIN", false).text()).contains("Eigener Account kann nicht deaktiviert werden.");
        assertThat(aendere(admin, "LESER", true).text()).contains("Eigene Admin-Rolle kann nicht geändert werden.");
        adminBrowser.sende("/benutzer/" + admin.getId() + "/loeschen");

        assertThat(adminBrowser.hole("/benutzer").text()).contains("Eigener Account kann nicht gelöscht werden.");
    }

    @Test
    void loeschen_verfasserVonKommentaren_wirdMitHinweisAbgelehnt() {
        Benutzer verfasser = daten.benutzer(Rolle.MANAGER, organisation);
        daten.kommentar(daten.aufgabe(organisation, a -> { }), verfasser);
        Benutzer ohneKommentare = daten.benutzer(Rolle.MANAGER, organisation);

        adminBrowser.sende("/benutzer/" + verfasser.getId() + "/loeschen");
        assertThat(adminBrowser.hole("/benutzer").text()).contains("Bitte stattdessen deaktivieren.");
        adminBrowser.sende("/benutzer/" + ohneKommentare.getId() + "/loeschen");

        assertThat(benutzer.existsById(verfasser.getId())).isTrue();
        assertThat(benutzer.existsById(ohneKommentare.getId())).isFalse();
    }

    @Test
    void passwortZuruecksetzen_machtDasAlteUngueltig() {
        Benutzer leser = daten.benutzer(Rolle.LESER, organisation);
        String formular = "/benutzer/" + leser.getId() + "/passwort";

        assertThat(adminBrowser.sende(formular, "neuesPasswort", NEUES_PASSWORT, "passwortBestaetigung", "anders").text())
                .contains("Die Passwörter stimmen nicht überein.");
        adminBrowser.sende(formular, "neuesPasswort", NEUES_PASSWORT, "passwortBestaetigung", NEUES_PASSWORT);

        assertThat(new Testbrowser(port).anmelden(leser.getBenutzername(), Testdaten.PASSWORT).ziel()).isEqualTo("/login?error");
        assertThat(new Testbrowser(port).anmelden(leser.getBenutzername(), NEUES_PASSWORT).ziel()).isEqualTo("/");
    }

    @Test
    void eigenesPasswort_mitFalschemBisherigen_bleibtUnveraendert() {
        String seite = adminBrowser.sende("/profil/passwort", "aktuellesPasswort", "falsch",
                "neuesPasswort", NEUES_PASSWORT, "passwortBestaetigung", NEUES_PASSWORT).text();

        assertThat(seite).contains("Das aktuelle Passwort ist nicht richtig.").doesNotContain(NEUES_PASSWORT);
        assertThat(new Testbrowser(port).anmelden(admin.getBenutzername(), Testdaten.PASSWORT).ziel()).isEqualTo("/");
    }

    @Test
    void eigenesPasswortAendern_meldetNurAndereGeraeteAb() {
        Benutzer leser = daten.benutzer(Rolle.LESER, organisation);
        Testbrowser hier = Testbrowser.angemeldet(port, leser);
        Testbrowser anderesGeraet = Testbrowser.angemeldet(port, leser);

        assertThat(hier.sende("/profil/passwort", "aktuellesPasswort", Testdaten.PASSWORT,
                "neuesPasswort", NEUES_PASSWORT, "passwortBestaetigung", NEUES_PASSWORT).ziel()).isEqualTo("/profil");

        assertThat(hier.hole("/profil").text()).contains("Passwort wurde geändert.");
        assertThat(anderesGeraet.hole("/profil").ziel()).isEqualTo("/login?beendet");
        assertThat(new Testbrowser(port).anmelden(leser.getBenutzername(), NEUES_PASSWORT).ziel()).isEqualTo("/");
    }
}
