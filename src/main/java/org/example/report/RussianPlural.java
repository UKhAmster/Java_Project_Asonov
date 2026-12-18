package org.example.report;

/** 1 друг, 2 друга, 5 друзей. */
final class RussianPlural {

    private RussianPlural() {
    }

    static String choose(long number, String one, String few, String many) {
        long lastTwo = Math.abs(number) % 100;
        long last = lastTwo % 10;
        if (lastTwo >= 11 && lastTwo <= 14) {
            return many;
        }
        if (last == 1) {
            return one;
        }
        if (last >= 2 && last <= 4) {
            return few;
        }
        return many;
    }
}
