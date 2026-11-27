package br.com.softwareonline.store.service.auth.ratelimit;

import br.com.softwareonline.store.exception.RateLimitedException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRateLimiterTest {

    @Test
    void blocksAfterTheCapacityPerKeyAndRule() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        for (int i = 0; i < RateLimitRule.LOGIN_BY_EMAIL.capacity(); i++) {
            limiter.consume(RateLimitRule.LOGIN_BY_EMAIL, "a@x.com");
        }

        assertThatThrownBy(() -> limiter.consume(RateLimitRule.LOGIN_BY_EMAIL, "a@x.com")).isInstanceOf(RateLimitedException.class);
        // Other key and other rule have their own buckets
        assertThatCode(() -> limiter.consume(RateLimitRule.LOGIN_BY_EMAIL, "b@x.com")).doesNotThrowAnyException();
        assertThatCode(() -> limiter.consume(RateLimitRule.LOGIN_BY_IP, "a@x.com")).doesNotThrowAnyException();
    }

    @Test
    void missingKeyIsNotLimited() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        for (int i = 0; i < 50; i++) {
            limiter.consume(RateLimitRule.LOGIN_BY_IP, null);
        }
        assertThat(limiter.size()).isZero();
    }

    @Test
    void evictionDropsOnlyFullBuckets() {
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        limiter.consume(RateLimitRule.LOGIN_BY_IP, "10.0.0.1");
        limiter.evictFullBuckets();
        assertThat(limiter.size()).isEqualTo(1); // one token used: still counting
    }
}
