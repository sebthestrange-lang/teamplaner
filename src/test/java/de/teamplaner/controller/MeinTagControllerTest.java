package de.teamplaner.controller;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class MeinTagControllerTest {

    @ParameterizedTest
    @CsvSource({"04:59, Guten Abend", "05:00, Guten Morgen", "10:59, Guten Morgen", "11:00, Guten Tag", "17:59, Guten Tag", "18:00, Guten Abend"})
    void gruss_passtZurTageszeit(LocalTime uhrzeit, String gruss) {
        assertThat(MeinTagController.gruss(uhrzeit)).isEqualTo(gruss);
    }
}
