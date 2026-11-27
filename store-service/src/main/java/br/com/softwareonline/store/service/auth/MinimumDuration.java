package br.com.softwareonline.store.service.auth;

import java.time.Duration;

/**
 * Makes an action take at least {@code minimum} (SPEC §6.4): "forgot password" and "resend
 * verification" must not answer faster when the e-mail does not exist. Runs OUTSIDE the
 * transaction (called by the controller), so no connection is held while waiting.
 */
public final class MinimumDuration {

    private MinimumDuration() {}

    public static void run(Duration minimum, Runnable action) {
        long start = System.nanoTime();
        try {
            action.run();
        } finally {
            long remaining = minimum.toNanos() - (System.nanoTime() - start);
            if (remaining > 0) {
                try {
                    Thread.sleep(Duration.ofNanos(remaining));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }
}
