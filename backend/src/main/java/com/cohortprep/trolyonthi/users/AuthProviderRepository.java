package com.cohortprep.trolyonthi.users;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthProviderRepository extends JpaRepository<AuthProvider, Long> {

    Optional<AuthProvider> findByProviderAndProviderUserId(AuthProviderType provider, String providerUserId);

    Optional<AuthProvider> findByUserIdAndProvider(Long userId, AuthProviderType provider);

    List<AuthProvider> findByUserIdOrderByCreatedAtAscIdAsc(Long userId);

    boolean existsByProviderAndProviderUserId(AuthProviderType provider, String providerUserId);

    long countByUserId(Long userId);
}
