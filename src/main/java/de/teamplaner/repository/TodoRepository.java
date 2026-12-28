package de.teamplaner.repository;

import de.teamplaner.model.Todo;
import de.teamplaner.model.enums.TodoWiederholung;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TodoRepository extends JpaRepository<Todo, Long>,
        JpaSpecificationExecutor<Todo> {

    List<Todo> findByErledigtFalseOrderByFaelligAmAsc();

    List<Todo> findByErledigtTrue();

    List<Todo> findByFaelligAmBeforeAndErledigtFalse(LocalDate datum);

    List<Todo> findByFaelligAmAndErledigtFalse(LocalDate datum);

    long countByErledigtFalse();

    long countByFaelligAmBeforeAndErledigtFalse(LocalDate datum);

    long countByOrganisationIdAndErledigtFalse(Long organisationId);

    long countByOrganisationIdAndFaelligAmBeforeAndErledigtFalse(Long organisationId, LocalDate datum);

    long countByOrganisationIdAndFaelligAmAndErledigtFalse(Long organisationId, LocalDate datum);

    boolean existsByOrganisationIdAndTitelAndWiederholungAndFaelligAmAndErledigtFalse(
            Long organisationId, String titel, TodoWiederholung wiederholung, LocalDate faelligAm);

    Optional<Todo> findByIdAndOrganisationId(Long id, Long organisationId);
}
