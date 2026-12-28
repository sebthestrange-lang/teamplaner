package de.teamplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PasswortRegelnTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "        "})
    void verstoss_leeresPasswort_verlangtEingabe(String passwort) {
        assertThat(PasswortRegeln.verstoss(passwort, passwort)).contains("Bitte ein Passwort eingeben.");
    }

    @Test
    void verstoss_siebenZeichen_nenntMindestlaenge() {
        assertThat(PasswortRegeln.verstoss("1234567", "1234567")).get().asString().contains("mindestens 8");
    }

    @Test
    void verstoss_mehrAls72Bytes_wirdAbgelehnt_umlauteZaehlenDoppelt() {
        assertThat(PasswortRegeln.verstoss("ä".repeat(36), "ä".repeat(36))).isEmpty();
        assertThat(PasswortRegeln.verstoss("ä".repeat(37), "ä".repeat(37))).get().asString().contains("zu lang");
    }

    @Test
    void verstoss_abweichendeBestaetigung_wirdAbgelehnt() {
        assertThat(PasswortRegeln.verstoss("12345678", "12345679")).get().asString().contains("stimmen nicht überein");
        assertThat(PasswortRegeln.verstoss("12345678", null)).isPresent();
    }

    @Test
    void verstoss_gueltigesPasswort_liefertNichts() {
        assertThat(PasswortRegeln.verstoss("12345678", "12345678")).isEmpty();
    }
}
