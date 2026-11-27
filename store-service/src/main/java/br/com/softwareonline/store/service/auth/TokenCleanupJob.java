package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.repository.OneTimeTokenRepository;
import br.com.softwareonline.store.repository.RefreshTokenRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Daily cleanup (SPEC §6.3): refresh tokens past expires_at (revoked ones are kept until then,
 * reuse detection needs them) and single-use tokens expired or used more than 7 days ago.
 * ShedLock: with several instances, only one runs it.
 */
@Component
public class TokenCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(TokenCleanupJob.class);
    static final Duration ONE_TIME_RETENTION = Duration.ofDays(7);

    private final RefreshTokenRepository refreshTokens;
    private final OneTimeTokenRepository oneTimeTokens;
    private final Clock clock;

    public TokenCleanupJob(RefreshTokenRepository refreshTokens, OneTimeTokenRepository oneTimeTokens, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.oneTimeTokens = oneTimeTokens;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "America/Bahia")
    @SchedulerLock(name = "token-cleanup", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    @Transactional
    public void cleanUp() {
        Instant now = clock.instant();
        int refresh = refreshTokens.deleteExpired(now);
        int oneTime = oneTimeTokens.deleteExpiredOrUsedBefore(now.minus(ONE_TIME_RETENTION));
        log.info("Token cleanup: {} refresh tokens and {} single-use tokens deleted", refresh, oneTime);
    }
}
