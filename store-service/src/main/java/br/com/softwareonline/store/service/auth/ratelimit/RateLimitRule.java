package br.com.softwareonline.store.service.auth.ratelimit;

import java.time.Duration;

/** Limits of SPEC §6.4: {@code capacity} attempts per {@code period}, per key (IP or e-mail). */
public enum RateLimitRule {
    LOGIN_BY_IP(10, Duration.ofMinutes(1)),
    LOGIN_BY_EMAIL(5, Duration.ofMinutes(1)),
    FORGOT_PASSWORD_BY_IP(10, Duration.ofMinutes(15)),
    FORGOT_PASSWORD_BY_EMAIL(3, Duration.ofMinutes(15)),
    RESEND_VERIFICATION_BY_IP(10, Duration.ofMinutes(15)),
    RESEND_VERIFICATION_BY_EMAIL(3, Duration.ofMinutes(15));

    private final int capacity;
    private final Duration period;

    RateLimitRule(int capacity, Duration period) {
        this.capacity = capacity;
        this.period = period;
    }

    public int capacity() { return capacity; }
    public Duration period() { return period; }
}
