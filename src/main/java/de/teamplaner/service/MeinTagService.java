package de.teamplaner.service;

import de.teamplaner.dto.MeinTagDTO;
import de.teamplaner.dto.MeineAufgabeDTO;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.model.enums.Tagesabschnitt;
import de.teamplaner.repository.AufgabeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Stellt zusammen, was für einen Mitarbeiter ansteht und wer auf ihn wartet. */
@Service
@RequiredArgsConstructor
public class MeinTagService {

    private final AufgabeRepository aufgabeRepository;
    private final BenutzerService benutzerService;

    @Transactional(readOnly = true)
    public MeinTagDTO fuer(Mitarbeiter mitarbeiter) {
        LocalDate heute = LocalDate.now();
        List<Aufgabe> alle = aufgabeRepository.findByMitarbeiter(mitarbeiter).stream().sorted(Aufgabe.NACH_DRINGLICHKEIT).toList();
        List<Aufgabe> wartende = aufgabeRepository.findOffeneBlockiertDurch(mitarbeiter, AufgabenStatus.ABGESCHLOSSEN);

        Map<Tagesabschnitt, List<MeineAufgabeDTO>> abschnitte = new TreeMap<>();
        for (Aufgabe aufgabe : alle) {
            if (istOffen(aufgabe)) {
                abschnitte.computeIfAbsent(Tagesabschnitt.fuer(aufgabe.getFaelligAm(), heute), a -> new ArrayList<>())
                        .add(mitAbhaengigkeiten(aufgabe, wartende));
            }
        }
        return new MeinTagDTO(abschnitte, alle.stream().filter(aufgabe -> wurdeErledigtAm(heute, aufgabe)).toList());
    }

    /** Eigene offene Aufgaben, die heute dran oder überfällig sind; 0, solange das Konto mit keinem Mitarbeiter verbunden ist. */
    public long anzahlHeuteDran() {
        Mitarbeiter ich = benutzerService.aktuellerBenutzer().getMitarbeiter();
        return ich == null ? 0 : aufgabeRepository.countByMitarbeiterAndFaelligAmLessThanEqualAndStatusNot(
                ich, LocalDate.now(), AufgabenStatus.ABGESCHLOSSEN);
    }

    private static MeineAufgabeDTO mitAbhaengigkeiten(Aufgabe aufgabe, List<Aufgabe> wartende) {
        return new MeineAufgabeDTO(aufgabe,
                aufgabe.getBlockiertVon().stream().filter(MeinTagService::istOffen).sorted(Aufgabe.NACH_DRINGLICHKEIT).toList(),
                wartende.stream().filter(andere -> andere.getBlockiertVon().contains(aufgabe)).toList());
    }

    private static boolean istOffen(Aufgabe aufgabe) {
        return aufgabe.getStatus() != AufgabenStatus.ABGESCHLOSSEN;
    }

    private static boolean wurdeErledigtAm(LocalDate tag, Aufgabe aufgabe) {
        return !istOffen(aufgabe) && aufgabe.getAbgeschlossenAm() != null && aufgabe.getAbgeschlossenAm().toLocalDate().isEqual(tag);
    }
}
