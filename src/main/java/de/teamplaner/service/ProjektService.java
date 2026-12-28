package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.dto.ProjektFilterDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.Team;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.repository.ProjektRepository;
import de.teamplaner.specification.ProjektSpecification;
import de.teamplaner.specification.Textsuche;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjektService {

    private static final Logger log = LoggerFactory.getLogger(ProjektService.class);

    private final ProjektRepository projektRepository;
    private final AufgabeRepository aufgabeRepository;
    private final OrgContext orgContext;
    private final AuditService auditService;

    private Specification<Projekt> byOrg() {
        Long orgId = orgContext.getOrgId();
        return (root, query, cb) -> cb.equal(root.get("organisation").get("id"), orgId);
    }

    public List<Projekt> alleProjekte() {
        return projektRepository.findAll(byOrg(), Sort.by("name"));
    }

    public List<Projekt> suchen(String text) {
        if (!StringUtils.hasText(text)) return List.of();
        return projektRepository.findAll(byOrg().and(Textsuche.inFeldern(text, "name", "beschreibung")));
    }

    public List<Projekt> mitFilter(ProjektFilterDTO filter) {
        return projektRepository.findAll(byOrg().and(ProjektSpecification.withFilter(filter)));
    }

    public List<Projekt> findByTeam(Team team) {
        return projektRepository.findByTeam(team);
    }

    public Optional<Projekt> findById(Long id) {
        return projektRepository.findByIdAndOrganisationId(id, orgContext.getOrgId());
    }

    public Projekt findByIdOrThrow(Long id) {
        return projektRepository.findByIdAndOrganisationId(id, orgContext.getOrgId())
                .orElseThrow(() -> new EntityNotFoundException("Projekt", id));
    }

    @Transactional
    public Projekt speichern(Projekt projekt) {
        boolean isNeu = projekt.getId() == null;
        if (isNeu) {
            projekt.setOrganisation(orgContext.getOrganisation());
        }
        log.debug("Speichere Projekt: {}", projekt.getName());
        Projekt gespeichert = projektRepository.save(projekt);
        auditService.log("Projekt", gespeichert.getId(), isNeu ? "CREATE" : "UPDATE");
        return gespeichert;
    }

    @Transactional
    public void loeschen(Long id) {
        findByIdOrThrow(id);
        log.debug("Lösche Projekt mit ID {}", id);
        projektRepository.deleteById(id);
        auditService.log("Projekt", id, "DELETE");
    }

    public List<Mitarbeiter> getBeteiligteMitarbeiter(Long projektId) {
        return aufgabeRepository.findByProjektId(projektId)
                .stream()
                .map(Aufgabe::getMitarbeiter)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    public Map<Long, Map<String, Long>> getAufgabenStatistikJeMitarbeiter(Long projektId) {
        List<Aufgabe> aufgaben = aufgabeRepository.findByProjektId(projektId);
        Map<Long, Map<String, Long>> statistik = new HashMap<>();
        for (Aufgabe aufgabe : aufgaben) {
            if (aufgabe.getMitarbeiter() == null) continue;
            Long mitarbeiterId = aufgabe.getMitarbeiter().getId();
            statistik.putIfAbsent(mitarbeiterId, new HashMap<>(Map.of("offen", 0L, "erledigt", 0L)));
            if (aufgabe.getStatus() == AufgabenStatus.ABGESCHLOSSEN) {
                statistik.get(mitarbeiterId).merge("erledigt", 1L, Long::sum);
            } else {
                statistik.get(mitarbeiterId).merge("offen", 1L, Long::sum);
            }
        }
        return statistik;
    }

    /** Projekte mit Fälligkeit im Zeitraum, beide Tage eingeschlossen. */
    public List<Projekt> faelligZwischen(LocalDate von, LocalDate bis) {
        Specification<Projekt> spec = byOrg().and(
                (root, query, cb) -> cb.between(root.get("faelligAm"), von, bis));
        return projektRepository.findAll(spec, Sort.by("name"));
    }
}
