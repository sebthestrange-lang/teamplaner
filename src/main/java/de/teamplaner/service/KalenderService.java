package de.teamplaner.service;

import de.teamplaner.dto.KalenderEintragDTO;
import de.teamplaner.dto.KalenderTagDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class KalenderService {

    private final ProjektService projektService;
    private final AufgabeService aufgabeService;
    private final TodoService todoService;

    /** Alle Tage der Wochen, die den Monat berühren (Montag bis Sonntag), samt ihrer Fälligkeiten. */
    public List<KalenderTagDTO> monatsraster(YearMonth monat) {
        LocalDate von = monat.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate bis = monat.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        Map<LocalDate, List<KalenderEintragDTO>> jeTag = eintraege(von, bis)
                .collect(Collectors.groupingBy(KalenderEintragDTO::datum));
        return von.datesUntil(bis.plusDays(1))
                .map(tag -> new KalenderTagDTO(tag, YearMonth.from(tag).equals(monat), jeTag.getOrDefault(tag, List.of())))
                .toList();
    }

    private Stream<KalenderEintragDTO> eintraege(LocalDate von, LocalDate bis) {
        return Stream.of(
                projektService.faelligZwischen(von, bis).stream().map(KalenderEintragDTO::von),
                aufgabeService.faelligZwischen(von, bis).stream().map(KalenderEintragDTO::von),
                todoService.faelligZwischen(von, bis).stream().map(KalenderEintragDTO::von)
        ).flatMap(Function.identity());
    }
}
