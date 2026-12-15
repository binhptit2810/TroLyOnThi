package com.cohortprep.trolyonthi.cohorts;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CohortRepository extends JpaRepository<Cohort, Long> {

    Optional<Cohort> findByJoinCode(String joinCode);

    boolean existsByJoinCode(String joinCode);
}
