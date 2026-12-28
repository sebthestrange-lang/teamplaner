package de.teamplaner.config;

import de.teamplaner.Integrationstest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@Integrationstest
@TestPropertySource(properties = "spring.h2.console.enabled=true")
class H2KonsoleTest {

    @Value("${local.server.port}") private int port;

    @Test
    void konsole_ohneAnmeldung_leitetZumLogin() throws IOException, InterruptedException {
        HttpRequest anfrage = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/h2-console/")).build();

        HttpResponse<Void> antwort = HttpClient.newHttpClient().send(anfrage, HttpResponse.BodyHandlers.discarding());

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(antwort.headers().firstValue("Location").orElseThrow()).endsWith("/login");
    }
}
