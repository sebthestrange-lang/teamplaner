package de.teamplaner.specification;

import de.teamplaner.dto.ProjektFilterDTO;
import de.teamplaner.model.Projekt;
import de.teamplaner.model.enums.ProjektStatus;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.time.LocalDate;

public class ProjektSpecification {

    private ProjektSpecification() {}

    public static Specification<Projekt> withFilter(ProjektFilterDTO filter) {
        return hatTeam(filter.getTeamId())
                .and(hatStatus(filter.getStatus()))
                .and(hatFaelligkeit(filter.getFaelligkeit()))
                .and(Textsuche.inFeldern(filter.getSuche(), "name", "beschreibung"));
    }

    private static Specification<Projekt> hatTeam(Long teamId) {
        if (teamId == null) return Specification.unrestricted();
        return (root, query, cb) -> cb.equal(root.get("team").get("id"), teamId);
    }

    private static Specification<Projekt> hatStatus(ProjektStatus status) {
        if (status == null) return Specification.unrestricted();
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    private static Specification<Projekt> hatFaelligkeit(String faelligkeit) {
        if (!StringUtils.hasText(faelligkeit)) return Specification.unrestricted();
        return switch (faelligkeit) {
            case "ueberfaellig" -> (root, query, cb) -> cb.and(
                    cb.lessThan(root.get("faelligAm"), LocalDate.now()),
                    cb.notEqual(root.get("status"), ProjektStatus.ABGESCHLOSSEN)
            );
            case "woche" -> (root, query, cb) ->
                    cb.between(root.get("faelligAm"), LocalDate.now(), LocalDate.now().plusDays(7));
            default -> Specification.unrestricted();
        };
    }
}
