package org.example.stats;

import org.example.dto.Friend;
import org.example.stats.model.CityShare;
import org.example.stats.model.FriendStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.example.TestData.deactivatedFriend;
import static org.example.TestData.friend;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FriendStatisticsCalculatorTest {

    private final FriendStatisticsCalculator calculator = new FriendStatisticsCalculator(2);

    private final List<Friend> friends = List.of(
            friend(1, "Москва", false),
            friend(2, "Москва", true),
            friend(3, "Казань", false),
            friend(4, "Абакан", false),
            friend(5, null, true),
            friend(6, "Москва", false),
            friend(7, "Казань", false),
            deactivatedFriend(8));

    @Test
    void countsTotalsAndClosedProfiles() {
        FriendStats stats = calculator.calculate(10, friends, 50, List.of());

        assertTrue(stats.available());
        assertEquals(10, stats.total(), "total берётся из count ответа VK");
        assertEquals(8, stats.loaded());
        assertEquals(2, stats.closedProfiles());
        assertEquals(25.0, stats.closedPercent());
        assertEquals(1, stats.deactivated());
    }

    @Test
    void topCitiesSortedByCountThenByName() {
        List<CityShare> top = calculator.calculate(8, friends, 50, List.of()).topCities();

        assertEquals(List.of(
                new CityShare("Москва", 3, 37.5),
                new CityShare("Казань", 2, 25.0)), top);
    }

    @Test
    void averagesSampleFriendCounts() {
        FriendStats stats = calculator.calculate(8, friends, 50, List.of(100, 200, 301));

        assertEquals(50, stats.firstFriendsAverage().sampleSize());
        assertEquals(3, stats.firstFriendsAverage().counted());
        assertEquals(200.33, stats.firstFriendsAverage().average());
    }

    @Test
    void handlesNoFriends() {
        FriendStats stats = calculator.calculate(0, List.of(), 50, List.of());

        assertEquals(0.0, stats.closedPercent());
        assertTrue(stats.topCities().isEmpty());
        assertEquals(0.0, stats.firstFriendsAverage().average());
    }
}
