package de.teamplaner.web;

import de.teamplaner.Integrationstest;
import de.teamplaner.Testdaten;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.web.Testbrowser.Antwort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
class FehlerseitenTest {

    @Value("${local.server.port}") private int port;
    @Autowired private Testdaten daten;

    private Testbrowser browser;

    @BeforeEach
    void anmelden() {
        browser = Testbrowser.angemeldet(port, daten.benutzer(Rolle.MANAGER, daten.organisation()));
    }

    private static void pruefeFehlerseite(Antwort antwort, int status) {
        assertThat(antwort.status()).isEqualTo(status);
        assertThat(antwort.text().strip()).contains(">" + status + "</div>", "Zum Dashboard")
                .doesNotContain("Whitelabel").endsWith("</html>");
    }

    @ParameterizedTest
    @CsvSource({
            "/gibt/es/nicht, 404",
            "/aufgaben/999999, 404",
            "/aufgaben/abc, 400",
            "/aufgaben?status=quatsch, 400",
            "/kalender?monat=2027-13, 400",
            "/dashboard/layout, 405",
            "/benutzer, 403"
    })
    void falscheAdresse_zeigtPassendeSeiteStattServerfehler(String adresse, int status) {
        pruefeFehlerseite(browser.hole(adresse), status);
    }

    @Test
    void doppelterSchraegstrich_wirdOhneWhitelabelAbgelehnt() {
        assertThat(browser.hole("//")).satisfies(antwort -> {
            assertThat(antwort.status()).isEqualTo(400);
            assertThat(antwort.text()).doesNotContain("Whitelabel");
        });
    }

    @Test
    void fehlenderEintrag_wirdBeimNamenGenannt() {
        assertThat(browser.hole("/aufgaben/999999").text()).contains("Aufgabe mit ID 999999 nicht gefunden");
    }

    @Test
    void fehlendeOderUngueltigeAngaben_sindEingabefehler() {
        pruefeFehlerseite(browser.sende("/teams/1/notizen"), 400);
        pruefeFehlerseite(browser.sende("/aufgaben/1/status", "status", "quatsch"), 400);
    }
}
