package org.example.stats.model;

import java.util.List;

/** withMembers: у скольких сообществ известен members_count. */
public record GroupStats(
        boolean available,
        String unavailableReason,
        int total,
        int withMembers,
        List<GroupSummary> topByMembers,
        double averageMembers,
        GroupSummary smallest,
        GroupSummary largest) {

    public static GroupStats unavailable(String reason) {
        return new GroupStats(false, reason, 0, 0, List.of(), 0, null, null);
    }
}
