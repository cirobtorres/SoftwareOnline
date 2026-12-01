package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.domain.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** {@code email} must already be normalized (User.normalizeEmail). */
    Optional<User> findByEmail(String email);

    boolean existsByRole(UserRole role);

    /** Admins that can receive operational e-mails (stock alert): enabled, with password and verified e-mail. */
    @Query("select u from User u where u.enabled = true and u.passwordHash is not null and u.emailVerifiedAt is not null")
    java.util.List<User> findActiveAdmins();

    /** There is at most one SUPER_ADMIN (unique partial index uq_users_single_super_admin). */
    Optional<User> findFirstByRole(UserRole role);

    /**
     * Atomic: counts one failed login; the attempt number {@code maxAttempts} locks the account
     * until {@code lockedUntil} and restarts the count. Both CASEs read the values from BEFORE the
     * update (SQL semantics), so concurrent failures are never lost.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update User u set
                u.failedAttempts = case when u.failedAttempts + 1 >= :maxAttempts then 0 else u.failedAttempts + 1 end,
                u.lockedUntil = case when u.failedAttempts + 1 >= :maxAttempts then :lockedUntil else u.lockedUntil end,
                u.updatedAt = :now
            where u.id = :id
            """)
    int registerFailedLogin(
            @Param("id") UUID id,
            @Param("maxAttempts") int maxAttempts,
            @Param("lockedUntil") Instant lockedUntil,
            @Param("now") Instant now);
}
