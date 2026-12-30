package com.cohortprep.trolyonthi.cohorts;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CohortMemberRepository extends JpaRepository<CohortMember, Long> {

    @Query("""
            select cm from CohortMember cm
            join fetch cm.cohort c
            join fetch c.owner
            where cm.user.id = :userId
            order by cm.joinedAt desc, cm.id desc
            """)
    List<CohortMember> findAllByUserIdWithCohortAndOwner(@Param("userId") Long userId);

    boolean existsByCohortIdAndUserId(Long cohortId, Long userId);

    Optional<CohortMember> findByCohortIdAndUserId(Long cohortId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CohortMember> findLockedByCohortIdAndUserId(Long cohortId, Long userId);

    long countByCohortId(Long cohortId);

    @Query("select cm.cohort.id, count(cm.id) from CohortMember cm where cm.cohort.id in :cohortIds group by cm.cohort.id")
    List<Object[]> countGroupedByCohortIds(@Param("cohortIds") Collection<Long> cohortIds);

    @Query("select cm.user.id, count(cm.id) from CohortMember cm where cm.user.id in :userIds group by cm.user.id")
    List<Object[]> countGroupedByUserIds(@Param("userIds") Collection<Long> userIds);

    void deleteAllByCohortId(Long cohortId);
}
