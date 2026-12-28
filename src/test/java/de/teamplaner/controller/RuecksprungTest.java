package de.teamplaner.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class RuecksprungTest {

    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @Test
    void zurVorherigenSeite_behaeltDieFilterDerEigenenSeite() {
        request.addHeader(HttpHeaders.REFERER, "http://localhost:8080/todos?status=offen&suche=M%C3%BCll");

        assertThat(Ruecksprung.zurVorherigenSeite(request, "/todos")).isEqualTo("redirect:/todos?status=offen&suche=M%C3%BCll");
    }

    @Test
    void zurVorherigenSeite_ohneReferer_nutztStandardziel() {
        assertThat(Ruecksprung.zurVorherigenSeite(request, "/todos")).isEqualTo("redirect:/todos");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://boese.example/todos", "http://localhost//boese.example", "javascript:alert(1)",
            "http://localhost", "/todos?status=offen", "http://localhost/%%%"})
    void zurVorherigenSeite_fremdeOderUngueltigeAdresse_nutztStandardziel(String referer) {
        request.addHeader(HttpHeaders.REFERER, referer);

        assertThat(Ruecksprung.zurVorherigenSeite(request, "/todos")).isEqualTo("redirect:/todos");
    }
}
