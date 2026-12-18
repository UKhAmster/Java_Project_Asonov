package org.example.dto;

/** {@code {"count": 42}} */
public record Counter(int count) {

    /** 0, если поля нет в JSON. */
    public static int valueOf(Counter counter) {
        return counter == null ? 0 : counter.count();
    }
}
