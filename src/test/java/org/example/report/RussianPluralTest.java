package org.example.report;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RussianPluralTest {

    @ParameterizedTest
    @CsvSource({"1,друг", "21,друг", "2,друга", "34,друга", "5,друзей", "11,друзей", "12,друзей",
            "14,друзей", "111,друзей", "0,друзей", "101,друг"})
    void choosesCorrectForm(long number, String expected) {
        assertEquals(expected, RussianPlural.choose(number, "друг", "друга", "друзей"));
    }
}
