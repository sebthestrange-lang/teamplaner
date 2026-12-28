package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.dto.AufgabeFilterDTO;
import de.teamplaner.dto.AufgabenUebersichtDTO;
import de.teamplaner.dto.MitarbeiterAuslastungDTO;
import de.teamplaner.dto.TeamAuslastungDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Aufgabe;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Team;
import de.teamplaner.model.enums.AufgabenStatus;
import de.teamplaner.repository.AufgabeRepository;
import de.teamplaner.specification.AufgabeSpecification;
import de.teamplaner.specification.Textsuche;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AufgabeService {

    private static final Logger log = LoggerFactory.getLogger(AufgabeService.class);

    /** So lange zeigen Liste, Board und Zeitplan eine erledigte Aufgabe, danach nur noch auf Wunsch. */
    static final int WOCHEN_FUER_ERLEDIGTES = 8;

    /** Offenes nach Dringlichkeit, dann Erledigtes, das Neueste zuerst. */
    private static final Comparator<Aufgabe> UEBERSICHT = Comparator
            .comparing((Aufgabe aufgabe) -> aufgabe.getStatus() == AufgabenStatus.ABGESCHLOSSEN)
            .thenComparing(Aufgabe::getAbgeschlossenAm, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Aufgabe.NACH_DRINGLICHKEIT);

    private final AufgabeRepository aufgabeRepository;
    private final OrgContext orgContext;
    private final AuditService auditService;

    private Specification<Aufgabe> byOrg() {
        Long orgId = orgContext.getOrgId();
        return (root, query, cb) -> cb.equal(root.get("organisation").get("id"), orgId);
    }

    public List<Aufgabe> alleAufgaben() {
        return aufgabeRepository.findAll(byOrg());
    }

    public List<Aufgabe> mitFilter(AufgabeFilterDTO filter) {
        return aufgabeRepository.findAll(byOrg().and(AufgabeSpecification.withFilter(filter)));
    }

    /** Wie {@link #mitFilter}, aber sortiert und ohne lange Erledigtes, solange der Filter nicht danach fragt. */
    public AufgabenUebersichtDTO uebersicht(AufgabeFilterDTO filter) {
        Specification<Aufgabe> passend = byOrg().and(AufgabeSpecification.withFilter(filter));
        if (filter.isAlle() || filter.getStatus() == AufgabenStatus.ABGESCHLOSSEN) {
            return new AufgabenUebersichtDTO(sortiert(aufgabeRepository.findAll(passend)), 0);
        }
        Specification<Aufgabe> langeErledigt = AufgabeSpecification.erledigtVor(
                LocalDate.now().minusWeeks(WOCHEN_FUER_ERLEDIGTES).atStartOfDay());
        return new AufgabenUebersichtDTO(sortiert(aufgabeRepository.findAll(passend.and(Specification.not(langeErledigt)))),
                aufgabeRepository.count(passend.and(langeErledigt)));
    }

    private static List<Aufgabe> sortiert(List<Aufgabe> aufgaben) {
        return aufgaben.stream().sorted(UEBERSICHT).toList();
    }

    public List<Aufgabe> suchen(String text) {
        if (!StringUtils.hasText(text)) return List.of();
        return aufgabeRepository.findAll(byOrg().and(Textsuche.inFeldern(text, "titel", "beschreibung")));
    }

    /** Offene Aufgaben, auf die diese noch warten könnte: unter true die aus demselben Projekt, unter false die übrigen. */
    public Map<Boolean, List<Aufgabe>> moeglicheBlocker(Aufgabe aufgabe) {
        return alleAufgaben().stream()
                .filter(andere -> andere.getStatus() != AufgabenStatus.ABGESCHLOSSEN && !aufgabe.getBlockiertVon().contains(andere))
                .filter(andere -> !wuerdeZyklusErstellen(aufgabe, andere))
                .sorted(Comparator.comparing(Aufgabe::getTitel))
                .collect(Collectors.partitioningBy(
                        andere -> aufgabe.getProjekt() != null && aufgabe.getProjekt().equals(andere.getProjekt())));
    }

    /** Verknüpft zwei Aufgaben; eine IllegalStateException nennt den Grund, wenn das nicht möglich ist. */
    @Transactional
    public void abhaengigkeitHinzufuegen(Long aufgabeId, Long blockiertVonId) {
        if (aufgabeId.equals(blockiertVonId)) {
            throw new IllegalStateException("Eine Aufgabe kann sich nicht selbst blockieren.");
        }
        Aufgabe aufgabe = findByIdOrThrow(aufgabeId);
        Aufgabe blocker = findByIdOrThrow(blockiertVonId);
        if (wuerdeZyklusErstellen(aufgabe, blocker)) {
            throw new IllegalStateException("Nicht möglich: „" + blocker.getTitel()
                    + "“ hängt selbst von dieser Aufgabe ab.");
        }
        aufgabe.getBlockiertVon().add(blocker);
        aufgabeRepository.save(aufgabe);
    }

    @Transactional
    public void abhaengigkeitEntfernen(Long aufgabeId, Long blockiertVonId) {
        Aufgabe aufgabe = findByIdOrThrow(aufgabeId);
        Aufgabe blocker = findByIdOrThrow(blockiertVonId);
        aufgabe.getBlockiertVon().remove(blocker);
        aufgabeRepository.save(aufgabe);
    }

    private boolean wuerdeZyklusErstellen(Aufgabe aufgabe, Aufgabe neuerBlocker) {
        return istErreichbar(neuerBlocker, aufgabe.getId(), new java.util.HashSet<>());
    }

    private boolean istErreichbar(Aufgabe von, Long zielId, java.util.Set<Long> besucht) {
        if (von.getId().equals(zielId)) return true;
        if (!besucht.add(von.getId())) return false;
        for (Aufgabe dep : von.getBlockiertVon()) {
            if (istErreichbar(dep, zielId, besucht)) return true;
        }
        return false;
    }

    public List<Aufgabe> findByProjektId(Long projektId) {
        return sortiert(aufgabeRepository.findByProjektId(projektId));
    }

    public List<Aufgabe> findByMitarbeiter(Mitarbeiter mitarbeiter) {
        return sortiert(aufgabeRepository.findByMitarbeiter(mitarbeiter));
    }

    public Optional<Aufgabe> findById(Long id) {
        return aufgabeRepository.findByIdAndOrganisationId(id, orgContext.getOrgId());
    }

    public Aufgabe findByIdOrThrow(Long id) {
        return aufgabeRepository.findByIdAndOrganisationId(id, orgContext.getOrgId())
                .orElseThrow(() -> new EntityNotFoundException("Aufgabe", id));
    }

    @Transactional
    public Aufgabe speichern(Aufgabe aufgabe) {
        boolean isNeu = aufgabe.getId() == null;
        if (isNeu) {
            aufgabe.setOrganisation(orgContext.getOrganisation());
        }
        abschlussdatumAnpassen(aufgabe);
        log.debug("Speichere Aufgabe: {}", aufgabe.getTitel());
        Aufgabe gespeichert = aufgabeRepository.save(aufgabe);
        auditService.log("Aufgabe", gespeichert.getId(), isNeu ? "CREATE" : "UPDATE");
        return gespeichert;
    }

    @Transactional
    public Aufgabe statusAendern(Long id, AufgabenStatus neuerStatus) {
        Aufgabe aufgabe = findByIdOrThrow(id);
        return statusAendern(aufgabe, neuerStatus);
    }

    @Transactional
    public Aufgabe statusAendern(Aufgabe aufgabe, AufgabenStatus neuerStatus) {
        aufgabe.setStatus(neuerStatus);
        abschlussdatumAnpassen(aufgabe);
        Aufgabe gespeichert = aufgabeRepository.save(aufgabe);
        auditService.log("Aufgabe", aufgabe.getId(), "UPDATE");
        return gespeichert;
    }

    /** Setzt Beginn und Fälligkeit, null entfernt sie. Läge der Beginn nach der neuen Fälligkeit, rückt er auf sie vor. */
    @Transactional
    public void terminieren(Long id, LocalDate beginnAm, LocalDate faelligAm) {
        Aufgabe aufgabe = findByIdOrThrow(id);
        boolean beginntZuSpaet = beginnAm != null && faelligAm != null && beginnAm.isAfter(faelligAm);
        aufgabe.setBeginnAm(beginntZuSpaet ? faelligAm : beginnAm);
        aufgabe.setFaelligAm(faelligAm);
        speichern(aufgabe);
    }

    private void abschlussdatumAnpassen(Aufgabe aufgabe) {
        if (aufgabe.getStatus() != AufgabenStatus.ABGESCHLOSSEN) {
            aufgabe.setAbgeschlossenAm(null);
        } else if (aufgabe.getAbgeschlossenAm() == null) {
            aufgabe.setAbgeschlossenAm(LocalDateTime.now());
        }
    }

    @Transactional
    public void loeschen(Long id) {
        findByIdOrThrow(id);
        log.debug("Lösche Aufgabe mit ID {}", id);
        aufgabeRepository.deleteById(id);
        auditService.log("Aufgabe", id, "DELETE");
    }

    public boolean isUeberfaellig(Aufgabe aufgabe) {
        return aufgabe.getFaelligAm() != null
                && aufgabe.getFaelligAm().isBefore(LocalDate.now())
                && aufgabe.getStatus() != AufgabenStatus.ABGESCHLOSSEN;
    }

    /** Heute fällige Aufgaben, die noch nicht abgeschlossen sind. */
    public List<Aufgabe> heuteFaellig() {
        Specification<Aufgabe> spec = byOrg().and(
                (root, query, cb) -> cb.and(
                        cb.equal(root.get("faelligAm"), LocalDate.now()),
                        cb.notEqual(root.get("status"), AufgabenStatus.ABGESCHLOSSEN)));
        return aufgabeRepository.findAll(spec);
    }

    /** Aufgaben mit Fälligkeit im Zeitraum, beide Tage eingeschlossen. */
    public List<Aufgabe> faelligZwischen(LocalDate von, LocalDate bis) {
        Specification<Aufgabe> spec = byOrg().and(
                (root, query, cb) -> cb.between(root.get("faelligAm"), von, bis));
        return aufgabeRepository.findAll(spec, Sort.by("titel"));
    }

    public List<Aufgabe> letzteAktivitaeten(int anzahl) {
        return aufgabeRepository.findAll(byOrg(),
                PageRequest.of(0, anzahl, Sort.by(Sort.Direction.DESC, "erstelltAm"))).getContent();
    }

    public long anzahlOffen() {
        Long orgId = orgContext.getOrgId();
        return aufgabeRepository.countByOrganisationIdAndStatus(orgId, AufgabenStatus.OFFEN)
             + aufgabeRepository.countByOrganisationIdAndStatus(orgId, AufgabenStatus.IN_BEARBEITUNG);
    }

    public long anzahlUeberfaellig() {
        return aufgabeRepository.countByOrganisationIdAndUeberfaellig(
                orgContext.getOrgId(), LocalDate.now(), AufgabenStatus.ABGESCHLOSSEN);
    }

    public long anzahlNachStatus(AufgabenStatus status) {
        return aufgabeRepository.countByOrganisationIdAndStatus(orgContext.getOrgId(), status);
    }

    /** Mitarbeiter mit offenen Aufgaben, die am stärksten belasteten zuerst. */
    public List<MitarbeiterAuslastungDTO> auslastungJeMitarbeiter() {
        return aufgabeRepository.zaehleJeMitarbeiter(orgContext.getOrgId(), AufgabenStatus.ABGESCHLOSSEN);
    }

    public TeamAuslastungDTO auslastungFuerTeam(Team team) {
        long offen         = aufgabeRepository.countByTeamAndStatus(team, AufgabenStatus.OFFEN);
        long inBearbeitung = aufgabeRepository.countByTeamAndStatus(team, AufgabenStatus.IN_BEARBEITUNG);
        long abgeschlossen = aufgabeRepository.countByTeamAndStatus(team, AufgabenStatus.ABGESCHLOSSEN);
        return new TeamAuslastungDTO(offen, inBearbeitung, abgeschlossen);
    }
}
