package de.teamplaner.repository;

import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Notiz;
import de.teamplaner.model.Team;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotizRepository extends JpaRepository<Notiz, Long> {

    List<Notiz> findByTeamOrderByErstelltAmDesc(Team team);

    List<Notiz> findByMitarbeiterOrderByErstelltAmDesc(Mitarbeiter mitarbeiter);

    Optional<Notiz> findByIdAndOrganisationId(Long id, Long organisationId);
}
