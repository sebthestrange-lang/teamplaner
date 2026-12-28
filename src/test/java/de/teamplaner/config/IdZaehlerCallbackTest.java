package de.teamplaner.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

class IdZaehlerCallbackTest {

    private static final DataSource DATENBANK = new DriverManagerDataSource("jdbc:h2:mem:idzaehler;DB_CLOSE_DELAY=-1", "sa", "");

    private final JdbcTemplate jdbc = new JdbcTemplate(DATENBANK);
    private final Flyway flyway = Flyway.configure().dataSource(DATENBANK)
            .locations("classpath:db/migration").callbacks(new IdZaehlerCallback()).load();

    @BeforeEach
    void schemaAnlegen() {
        flyway.migrate();
    }

    private long hoechsteId() {
        return jdbc.queryForObject("SELECT MAX(id) FROM teams", Long.class);
    }

    private void zaehlerSetzen(long naechsteId) {
        jdbc.execute("ALTER TABLE teams ALTER COLUMN id RESTART WITH " + naechsteId);
    }

    private void teamAnlegen() {
        jdbc.update("INSERT INTO teams (name) VALUES ('Neu')");
    }

    @Test
    void migrate_zurueckgefallenerZaehler_vergibtWiederFreieIds() {
        long bisher = hoechsteId();
        zaehlerSetzen(1);

        flyway.migrate();
        teamAnlegen();

        assertThat(hoechsteId()).isEqualTo(bisher + 1);
    }

    @Test
    void migrate_weiterVorausliegenderZaehler_bleibtStehen() {
        long voraus = hoechsteId() + 100;
        zaehlerSetzen(voraus);

        flyway.migrate();
        teamAnlegen();

        assertThat(hoechsteId()).isEqualTo(voraus);
    }
}
