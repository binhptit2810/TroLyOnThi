package com.cohortprep.trolyonthi.users;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockCredentials(@Param("id") Long id);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRole(UserRole role);

    long countByRoleAndStatus(UserRole role, UserStatus status);

    boolean existsByIdAndStatus(Long id, UserStatus status);

    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:status is null or u.status = :status)
              and (:term = '' or locate(lower(:term), lower(u.displayName)) > 0
                   or locate(lower(:term), lower(u.email)) > 0)
            order by u.createdAt desc, u.id desc
            """)
    List<User> searchUsers(@Param("term") String term, @Param("role") UserRole role,
                           @Param("status") UserStatus status);
}
