package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.OneTimeToken;
import br.com.softwareonline.store.domain.TokenPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {

    Optional<OneTimeToken> findByTokenHash(String tokenHash);

    /** A new token of the same purpose invalidates the previous ones (they expire now). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update OneTimeToken t set t.expiresAt = :now
            where t.userId = :userId and t.purpose = :purpose and t.usedAt is null and t.expiresAt > :now
            """)
    int invalidateActive(@Param("userId") UUID userId, @Param("purpose") TokenPurpose purpose, @Param("now") Instant now);

    /** Atomic single use: @return 1 if this call consumed it, 0 if it was used/expired meanwhile. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update OneTimeToken t set t.usedAt = :now where t.id = :id and t.usedAt is null and t.expiresAt > :now")
    int markUsed(@Param("id") UUID id, @Param("now") Instant now);

    /** Cleanup job: expired more than a while ago, or used more than a while ago. */
    @Modifying
    @Query("delete from OneTimeToken t where t.expiresAt < :before or t.usedAt < :before")
    int deleteExpiredOrUsedBefore(@Param("before") Instant before);
}
