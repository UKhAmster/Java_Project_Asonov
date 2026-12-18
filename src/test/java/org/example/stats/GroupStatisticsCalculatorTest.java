package org.example.stats;

import org.example.stats.model.GroupStats;
import org.example.stats.model.GroupSummary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.example.TestData.group;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GroupStatisticsCalculatorTest {

    private final GroupStatisticsCalculator calculator = new GroupStatisticsCalculator(2);

    @Test
    void computesTopAverageMinAndMax() {
        GroupStats stats = calculator.calculate(5, List.of(
                group(1, "Маленькая", 10),
                group(2, "Большая", 1000),
                group(3, "Средняя", 290),
                group(4, "Без счётчика", null)));

        assertEquals(5, stats.total());
        assertEquals(3, stats.withMembers());
        assertEquals(List.of("Большая", "Средняя"),
                stats.topByMembers().stream().map(GroupSummary::name).toList());
        assertEquals(433.33, stats.averageMembers());
        assertEquals("Маленькая", stats.smallest().name());
        assertEquals("Большая", stats.largest().name());
    }

    @Test
    void handlesNoGroups() {
        GroupStats stats = calculator.calculate(0, List.of());

        assertEquals(0.0, stats.averageMembers());
        assertNull(stats.smallest());
        assertNull(stats.largest());
    }
}
