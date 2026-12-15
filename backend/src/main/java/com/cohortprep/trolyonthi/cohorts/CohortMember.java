package com.cohortprep.trolyonthi.cohorts;

import com.cohortprep.trolyonthi.users.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "cohort_members")
public class CohortMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cohort_id", nullable = false)
    private Cohort cohort;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "member_role", nullable = false, length = 32)
    private CohortMemberRole memberRole;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    protected CohortMember() {
    }

    public CohortMember(Cohort cohort, User user, CohortMemberRole memberRole) {
        this.cohort = cohort;
        this.user = user;
        this.memberRole = memberRole;
    }

    @PrePersist
    void onCreate() {
        if (this.joinedAt == null) {
            this.joinedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Cohort getCohort() {
        return cohort;
    }

    public User getUser() {
        return user;
    }

    public CohortMemberRole getMemberRole() {
        return memberRole;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}
