package de.teamplaner.web;

import de.teamplaner.Testdaten;
import de.teamplaner.model.Benutzer;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Kleiner Browser-Ersatz: merkt sich Cookies und das CSRF-Token der zuletzt geladenen Seite, folgt aber keinen Weiterleitungen. */
final class Testbrowser {

    /** @param ziel Pfad einer Weiterleitung oder null */
    record Antwort(int status, String text, String ziel, HttpHeaders kopf) {
    }

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    private final String basis;
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private String csrf = "";

    Testbrowser(int port) {
        this.basis = "http://localhost:" + port;
    }

    static Testbrowser angemeldet(int port, Benutzer benutzer) {
        Testbrowser browser = new Testbrowser(port);
        browser.anmelden(benutzer.getBenutzername(), Testdaten.PASSWORT);
        browser.hole("/profil"); // liefert das CSRF-Token der neuen Sitzung
        return browser;
    }

    Antwort anmelden(String benutzername, String passwort) {
        hole("/login");
        return sende("/login", "benutzername", benutzername, "passwort", passwort);
    }

    String basis() {
        return basis;
    }

    Antwort hole(String pfad) {
        return anfrage(neueAnfrage(pfad).GET());
    }

    /** Schickt ein Formular ab; Felder stehen abwechselnd als Name und Wert. */
    Antwort sende(String pfad, String... felder) {
        return anfrage(neueAnfrage(pfad)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(BodyPublishers.ofString(formular(felder))));
    }

    Antwort sendeMitKopf(String kopf, String wert, String pfad, String... felder) {
        return anfrage(neueAnfrage(pfad).header(kopf, wert)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(BodyPublishers.ofString(formular(felder))));
    }

    Antwort ladeHoch(String pfad, String dateiname, String inhalt) {
        String koerper = """
                --grenze\r
                Content-Disposition: form-data; name="_csrf"\r
                \r
                %s\r
                --grenze\r
                Content-Disposition: form-data; name="file"; filename="%s"\r
                Content-Type: application/octet-stream\r
                \r
                %s\r
                --grenze--\r
                """.formatted(csrf, dateiname, inhalt);
        return anfrage(neueAnfrage(pfad).header("Content-Type", "multipart/form-data; boundary=grenze")
                .POST(BodyPublishers.ofString(koerper)));
    }

    void vergissCsrfToken() {
        csrf = "ungueltig";
    }

    private HttpRequest.Builder neueAnfrage(String pfad) {
        HttpRequest.Builder anfrage = HttpRequest.newBuilder(URI.create(basis + pfad)).header("Accept", "text/html");
        if (!cookies.isEmpty()) {
            anfrage.header("Cookie", cookies.entrySet().stream()
                    .map(cookie -> cookie.getKey() + "=" + cookie.getValue()).collect(Collectors.joining("; ")));
        }
        return anfrage;
    }

    private String formular(String... felder) {
        StringBuilder inhalt = new StringBuilder("_csrf=").append(kodiert(csrf));
        for (int i = 0; i < felder.length; i += 2) {
            inhalt.append('&').append(kodiert(felder[i])).append('=').append(kodiert(felder[i + 1]));
        }
        return inhalt.toString();
    }

    private static String kodiert(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private Antwort anfrage(HttpRequest.Builder anfrage) {
        try {
            HttpResponse<String> antwort = CLIENT.send(anfrage.build(), BodyHandlers.ofString());
            antwort.headers().allValues("Set-Cookie").forEach(this::merkeCookie);
            Matcher token = CSRF.matcher(antwort.body());
            if (token.find()) csrf = token.group(1);
            String ziel = antwort.headers().firstValue("Location").map(adresse -> adresse.replace(basis, "")).orElse(null);
            return new Antwort(antwort.statusCode(), antwort.body(), ziel, antwort.headers());
        } catch (IOException e) {
            throw new IllegalStateException("Anfrage fehlgeschlagen – bricht die Seite beim Rendern ab?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private void merkeCookie(String kopf) {
        String[] teile = kopf.split(";", 2)[0].split("=", 2);
        cookies.put(teile[0], teile[1]);
    }
}
