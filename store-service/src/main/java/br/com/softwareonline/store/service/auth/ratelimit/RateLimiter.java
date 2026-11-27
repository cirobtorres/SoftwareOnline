package br.com.softwareonline.store.service.auth.ratelimit;

/**
 * Rate limiting behind an interface (SPEC §6.4): today in memory (InMemoryRateLimiter, one
 * bucket set per instance); a Redis implementation can replace it without touching the callers.
 */
public interface RateLimiter {

    /**
     * Consumes one attempt of {@code key} under {@code rule}. A null/blank key is not limited.
     * @throws br.com.softwareonline.store.exception.RateLimitedException when the limit is reached
     */
    void consume(RateLimitRule rule, String key);
}
