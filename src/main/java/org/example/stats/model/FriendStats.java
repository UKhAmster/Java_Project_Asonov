package org.example.stats.model;

import java.util.List;

/** Проценты считаются от числа загруженных друзей (loaded). */
public record FriendStats(
        boolean available,
        String unavailableReason,
        int total,
        int loaded,
        long closedProfiles,
        double closedPercent,
        long deactivated,
        List<CityShare> topCities,
        SampleAverage firstFriendsAverage) {

    public static FriendStats unavailable(String reason) {
        return new FriendStats(false, reason, 0, 0, 0, 0, 0, List.of(), null);
    }
}
