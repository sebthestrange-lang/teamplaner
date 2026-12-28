package de.teamplaner.specification;

import de.teamplaner.dto.MitarbeiterFilterDTO;
import de.teamplaner.model.Mitarbeiter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public class MitarbeiterSpecification {

    private MitarbeiterSpecification() {}

    public static Specification<Mitarbeiter> withFilter(MitarbeiterFilterDTO filter) {
        return hatTeam(filter.getTeamId())
                .and(hatRolle(filter.getRolle()))
                .and(Textsuche.inFeldern(filter.getSuche(), "vorname", "nachname", "email"));
    }

    private static Specification<Mitarbeiter> hatTeam(Long teamId) {
        if (teamId == null) return Specification.unrestricted();
        return (root, query, cb) -> cb.equal(root.get("team").get("id"), teamId);
    }

    private static Specification<Mitarbeiter> hatRolle(String rolle) {
        if (!StringUtils.hasText(rolle)) return Specification.unrestricted();
        return (root, query, cb) ->
                cb.like(cb.lower(root.get("rolle")), "%" + rolle.toLowerCase() + "%");
    }
}
