package de.teamplaner.config;

import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;

/**
 * Hebt zurückgefallene ID-Zähler bei jedem Start an.
 * <p>
 * Wird die App nach einer Migration mit ALTER TABLE hart beendet (etwa über den Stopp-Knopf der IDE), kennt H2
 * danach nur noch den alten Zählerstand und vergibt vorhandene IDs erneut – jedes Anlegen schlägt dann fehl.
 */
@Component
public class IdZaehlerCallback implements Callback {

    private static final Logger log = LoggerFactory.getLogger(IdZaehlerCallback.class);

    private static final String ZAEHLER = """
            SELECT TABLE_NAME, COLUMN_NAME, IDENTITY_BASE FROM INFORMATION_SCHEMA.COLUMNS
            WHERE TABLE_SCHEMA = CURRENT_SCHEMA AND IS_IDENTITY = 'YES'""";

    private record Zaehler(String tabelle, String spalte, long naechsteId) {
    }

    @Override
    public boolean supports(Event event, Context context) {
        return event == Event.AFTER_MIGRATE;
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return true;
    }

    @Override
    public String getCallbackName() {
        return "idZaehler";
    }

    @Override
    public void handle(Event event, Context context) {
        JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(context.getConnection(), true));
        jdbc.query(ZAEHLER, (zeile, nr) -> new Zaehler(zeile.getString(1), zeile.getString(2), zeile.getLong(3)))
                .forEach(zaehler -> anheben(jdbc, zaehler));
    }

    private void anheben(JdbcTemplate jdbc, Zaehler zaehler) {
        long hoechsteId = jdbc.queryForObject("SELECT COALESCE(MAX(\"%s\"), 0) FROM \"%s\""
                .formatted(zaehler.spalte(), zaehler.tabelle()), Long.class);
        if (hoechsteId < zaehler.naechsteId()) {
            return;
        }
        jdbc.execute("ALTER TABLE \"%s\" ALTER COLUMN \"%s\" RESTART WITH %d"
                .formatted(zaehler.tabelle(), zaehler.spalte(), hoechsteId + 1));
        log.warn("ID-Zähler der Tabelle {} von {} auf {} angehoben",
                zaehler.tabelle(), zaehler.naechsteId(), hoechsteId + 1);
    }
}
