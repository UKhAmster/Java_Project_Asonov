package org.example.client;

import java.time.Duration;

/** Минимальный интервал между запросами. Потокобезопасен. */
final class RequestThrottler {

    private final long minIntervalNanos;
    private long nextAllowedAt = System.nanoTime();

    RequestThrottler(Duration minInterval) {
        this.minIntervalNanos = minInterval.toNanos();
    }

    synchronized void awaitTurn() throws InterruptedException {
        long waitNanos = nextAllowedAt - System.nanoTime();
        if (waitNanos > 0) {
            Thread.sleep(Duration.ofNanos(waitNanos));
        }
        nextAllowedAt = System.nanoTime() + minIntervalNanos;
    }
}
