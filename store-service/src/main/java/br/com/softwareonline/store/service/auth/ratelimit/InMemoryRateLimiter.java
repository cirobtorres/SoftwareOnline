package br.com.softwareonline.store.service.auth.ratelimit;

import br.com.softwareonline.store.exception.RateLimitedException;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bucket4j in memory. Limitation: with several store instances each one counts on its own
 * (the effective limit is multiplied by the number of instances). Swap for Redis to share.
 */
@Component
public class InMemoryRateLimiter implements RateLimiter {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    public void consume(RateLimitRule rule, String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        Bucket bucket = buckets.computeIfAbsent(rule.name() + ":" + key, ignored -> newBucket(rule));
        if (!bucket.tryConsume(1)) {
            throw new RateLimitedException();
        }
    }

    /** A full bucket is the same as a new one: dropping it frees memory without changing any limit. */
    @Scheduled(fixedDelayString = "PT10M")
    void evictFullBuckets() {
        buckets.entrySet().removeIf(entry -> {
            RateLimitRule rule = RateLimitRule.valueOf(entry.getKey().substring(0, entry.getKey().indexOf(':')));
            return entry.getValue().getAvailableTokens() >= rule.capacity();
        });
    }

    int size() {
        return buckets.size();
    }

    private static Bucket newBucket(RateLimitRule rule) {
        return Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(rule.capacity()).refillGreedy(rule.capacity(), rule.period()).build())
                .build();
    }
}
