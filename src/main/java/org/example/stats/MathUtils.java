package org.example.stats;

final class MathUtils {

    private MathUtils() {
    }

    /** Если whole равно 0, вернёт 0. */
    static double percent(long part, long whole) {
        return whole == 0 ? 0 : round(part * 100.0 / whole);
    }

    /** До двух знаков. */
    static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
