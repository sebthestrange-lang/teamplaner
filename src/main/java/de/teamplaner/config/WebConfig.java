package de.teamplaner.config;

import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Team;
import de.teamplaner.service.MitarbeiterService;
import de.teamplaner.service.ProjektService;
import de.teamplaner.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.Formatter;
import org.springframework.format.FormatterRegistry;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final TeamService teamService;
    private final ProjektService projektService;
    private final MitarbeiterService mitarbeiterService;

    /** Die Suche läuft über die Services, damit sich nur Einträge der eigenen Organisation zuweisen lassen. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addFormatterForFieldType(Team.class, idFormatter(teamService::findById, Team::getId));
        registry.addFormatterForFieldType(Projekt.class, idFormatter(projektService::findById, Projekt::getId));
        registry.addFormatterForFieldType(Mitarbeiter.class, idFormatter(mitarbeiterService::findById, Mitarbeiter::getId));
    }

    private static <T> Formatter<T> idFormatter(Function<Long, Optional<T>> suche, Function<T, Long> id) {
        return new Formatter<>() {
            @Override
            public T parse(String text, Locale locale) {
                if (!StringUtils.hasText(text)) return null;
                return suche.apply(Long.valueOf(text))
                        .orElseThrow(() -> new IllegalArgumentException("Kein Eintrag mit der ID " + text));
            }

            @Override
            public String print(T entitaet, Locale locale) {
                return (entitaet == null || id.apply(entitaet) == null) ? "" : String.valueOf(id.apply(entitaet));
            }
        };
    }
}
