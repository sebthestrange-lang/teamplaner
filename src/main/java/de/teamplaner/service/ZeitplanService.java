package de.teamplaner.service;

import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.dto.ZeitplanBalkenDTO;
import de.teamplaner.dto.ZeitplanDTO;
import de.teamplaner.dto.ZeitplanGruppeDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.enums.AufgabenStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Ordnet Aufgaben als Balken auf einer Zeitachse an, gruppiert nach Projekten. */
@Service
@RequiredArgsConstructor
public class ZeitplanService {

    private static final int WOCHEN_VORAUS_MINDESTENS = 26;
    private static final int WOCHEN_NACH_DEM_LETZTEN_BALKEN = 4;

    /** Darüber hinaus wächst die Achse nicht: Ein Tippfehler wie das Jahr 2206 ergäbe sonst zehntausende Tage. */
    private static final int JAHRE_ZURUECK = 1;
    private static final int JAHRE_VORAUS = 2;

    private static final Comparator<ZeitplanBalkenDTO> REIHENFOLGE = Comparator.comparing(ZeitplanBalkenDTO::von)
            .thenComparing(ZeitplanBalkenDTO::bis)
            .thenComparing(balken -> balken.aufgabe().getId());

    private final AufgabeService aufgabeService;

    @Transactional(readOnly = true)
    public ZeitplanDTO erstellen(AufgabeFilterDTO filter) {
        LocalDate heute = LocalDate.now();
        List<Aufgabe> aufgaben = aufgabeService.mitFilter(filter);
        List<ZeitplanBalkenDTO> balken = aufgaben.stream()
                .map(ZeitplanBalkenDTO::aus).flatMap(Optional::stream)
                .filter(einer -> !einer.erledigt() || !einer.bis().isBefore(heute.minusWeeks(AufgabeService.WOCHEN_FUER_ERLEDIGTES)))
                .sorted(REIHENFOLGE).toList();
        List<Aufgabe> ohneTermin = aufgaben.stream()
                .filter(aufgabe -> aufgabe.getStatus() != AufgabenStatus.ABGESCHLOSSEN && aufgabe.getFaelligAm() == null)
                .sorted(Comparator.comparing(Aufgabe::getTitel)).toList();
        return new ZeitplanDTO(beginn(balken, heute), ende(balken, heute), gruppieren(balken), ohneTermin);
    }

    private static LocalDate beginn(List<ZeitplanBalkenDTO> balken, LocalDate heute) {
        LocalDate frueheste = heute.minusYears(JAHRE_ZURUECK);
        return Stream.concat(Stream.of(heute.minusWeeks(1)), balken.stream().map(ZeitplanBalkenDTO::von))
                .map(tag -> tag.isBefore(frueheste) ? frueheste : tag)
                .min(Comparator.naturalOrder()).orElseThrow()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static LocalDate ende(List<ZeitplanBalkenDTO> balken, LocalDate heute) {
        LocalDate spaeteste = heute.plusYears(JAHRE_VORAUS);
        return Stream.concat(Stream.of(heute.plusWeeks(WOCHEN_VORAUS_MINDESTENS)),
                        balken.stream().map(einer -> einer.bis().plusWeeks(WOCHEN_NACH_DEM_LETZTEN_BALKEN)))
                .map(tag -> tag.isAfter(spaeteste) ? spaeteste : tag)
                .max(Comparator.naturalOrder()).orElseThrow()
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }

    /** Projekte in der Reihenfolge ihres ersten Balkens; was zu keinem Projekt gehört, steht am Ende. */
    private List<ZeitplanGruppeDTO> gruppieren(List<ZeitplanBalkenDTO> balken) {
        Map<Projekt, List<ZeitplanBalkenDTO>> jeProjekt = new LinkedHashMap<>();
        balken.forEach(einer -> jeProjekt.computeIfAbsent(einer.aufgabe().getProjekt(), p -> new ArrayList<>()).add(einer));
        List<ZeitplanBalkenDTO> ohneProjekt = jeProjekt.remove(null);

        List<Aufgabe> alle = aufgabeService.alleAufgaben();
        List<ZeitplanGruppeDTO> gruppen = new ArrayList<>();
        jeProjekt.forEach((projekt, seine) -> gruppen.add(gruppe(projekt, seine, alle)));
        if (ohneProjekt != null) gruppen.add(gruppe(null, ohneProjekt, alle));
        return gruppen;
    }

    private static ZeitplanGruppeDTO gruppe(Projekt projekt, List<ZeitplanBalkenDTO> balken, List<Aufgabe> alle) {
        List<Aufgabe> seine = projekt == null ? List.of() : alle.stream().filter(aufgabe -> projekt.equals(aufgabe.getProjekt())).toList();
        long erledigt = seine.stream().filter(aufgabe -> aufgabe.getStatus() == AufgabenStatus.ABGESCHLOSSEN).count();
        return new ZeitplanGruppeDTO(projekt, balken, erledigt, seine.size());
    }
}
