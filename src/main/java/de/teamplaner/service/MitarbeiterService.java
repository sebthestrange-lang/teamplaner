package de.teamplaner.service;

import de.teamplaner.config.OrgContext;
import de.teamplaner.dto.MitarbeiterFilterDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Team;
import de.teamplaner.repository.MitarbeiterRepository;
import de.teamplaner.specification.MitarbeiterSpecification;
import de.teamplaner.specification.Textsuche;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MitarbeiterService {

    private static final Logger log = LoggerFactory.getLogger(MitarbeiterService.class);

    private final MitarbeiterRepository mitarbeiterRepository;
    private final OrgContext orgContext;
    private final AuditService auditService;

    private Specification<Mitarbeiter> byOrg() {
        Long orgId = orgContext.getOrgId();
        return (root, query, cb) -> cb.equal(root.get("organisation").get("id"), orgId);
    }

    public List<Mitarbeiter> alleMitarbeiter() {
        return mitarbeiterRepository.findAll(byOrg(), Sort.by("vorname", "nachname"));
    }

    public List<Mitarbeiter> suchen(String text) {
        if (!StringUtils.hasText(text)) return List.of();
        return mitarbeiterRepository.findAll(byOrg().and(Textsuche.inFeldern(text, "vorname", "nachname", "email")));
    }

    public List<Mitarbeiter> mitFilter(MitarbeiterFilterDTO filter) {
        return mitarbeiterRepository.findAll(byOrg().and(MitarbeiterSpecification.withFilter(filter)));
    }

    public List<Mitarbeiter> findByTeam(Team team) {
        return mitarbeiterRepository.findByTeamOrderByNachnameAsc(team);
    }

    public Optional<Mitarbeiter> findById(Long id) {
        return mitarbeiterRepository.findByIdAndOrganisationId(id, orgContext.getOrgId());
    }

    public Mitarbeiter findByIdOrThrow(Long id) {
        return mitarbeiterRepository.findByIdAndOrganisationId(id, orgContext.getOrgId())
                .orElseThrow(() -> new EntityNotFoundException("Mitarbeiter", id));
    }

    @Transactional
    public Mitarbeiter speichern(Mitarbeiter mitarbeiter) {
        boolean isNeu = mitarbeiter.getId() == null;
        if (isNeu) {
            mitarbeiter.setOrganisation(orgContext.getOrganisation());
        }
        log.debug("Speichere Mitarbeiter: {} {}", mitarbeiter.getVorname(), mitarbeiter.getNachname());
        Mitarbeiter gespeichert = mitarbeiterRepository.save(mitarbeiter);
        auditService.log("Mitarbeiter", gespeichert.getId(), isNeu ? "CREATE" : "UPDATE");
        return gespeichert;
    }

    @Transactional
    public void loeschen(Long id) {
        findByIdOrThrow(id);
        log.debug("Lösche Mitarbeiter mit ID {}", id);
        mitarbeiterRepository.deleteById(id);
        auditService.log("Mitarbeiter", id, "DELETE");
    }

    public List<Mitarbeiter> findOhneTeam() {
        return mitarbeiterRepository.findByOrganisationIdAndTeamIsNullOrderByNachnameAsc(orgContext.getOrgId());
    }

    @Transactional
    public void zuTeamZuweisen(Long mitarbeiterId, Team team) {
        Mitarbeiter mitarbeiter = findByIdOrThrow(mitarbeiterId);
        mitarbeiter.setTeam(team);
        mitarbeiterRepository.save(mitarbeiter);
        log.debug("Mitarbeiter {} dem Team {} zugewiesen", mitarbeiter.getVollstaendigerName(), team.getName());
    }

    /** Entfernt den Mitarbeiter aus genau diesem Team; gehört er nicht (mehr) dazu, bleibt alles, wie es ist. */
    @Transactional
    public void ausTeamEntfernen(Long mitarbeiterId, Team team) {
        Mitarbeiter mitarbeiter = findByIdOrThrow(mitarbeiterId);
        if (!team.equals(mitarbeiter.getTeam())) {
            throw new IllegalStateException(mitarbeiter.getVollstaendigerName() + " gehört nicht zum Team " + team.getName() + ".");
        }
        mitarbeiter.setTeam(null);
        mitarbeiterRepository.save(mitarbeiter);
        log.debug("Mitarbeiter {} aus Team entfernt", mitarbeiter.getVollstaendigerName());
    }

    public long anzahl() {
        return mitarbeiterRepository.countByOrganisationId(orgContext.getOrgId());
    }
}
