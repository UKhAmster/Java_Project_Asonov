package org.example.stats.model;

import java.util.List;
import java.util.Map;

/** analyzed: сколько последних записей разобрано, totalOnWall: сколько их на стене всего. */
public record PostStats(
        boolean available,
        String unavailableReason,
        int analyzed,
        int totalOnWall,
        double averageActivity,
        List<PostSummary> topPosts,
        double averageTextLength,
        Map<String, Long> typeDistribution) {

    public static PostStats unavailable(String reason) {
        return new PostStats(false, reason, 0, 0, 0, List.of(), 0, Map.of());
    }
}
