package org.example.stats;

import org.example.dto.Post;
import org.example.stats.model.PostStats;
import org.example.stats.model.PostSummary;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.example.TestData.post;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PostStatisticsCalculatorTest {

    private final PostStatisticsCalculator calculator = new PostStatisticsCalculator(2);

    private final List<Post> posts = List.of(
            post(1, "abcd", "post", 1, 0, 0),         // активность 1
            post(2, "ab", "copy", 10, 5, 5),          // 20
            post(3, null, "post", 3, 3, 3),           // 9
            post(4, "abcdef", "reply", 0, 0, 0));     // 0

    @Test
    void computesAveragesAndTop() {
        PostStats stats = calculator.calculate(250, posts);

        assertEquals(4, stats.analyzed());
        assertEquals(250, stats.totalOnWall());
        assertEquals(7.5, stats.averageActivity());
        assertEquals(3.0, stats.averageTextLength());
        assertEquals(List.of(2L, 3L), stats.topPosts().stream().map(PostSummary::id).toList());
        assertEquals(20, stats.topPosts().getFirst().activity());
    }

    @Test
    void distributionContainsAllKnownTypesInFixedOrder() {
        Map<String, Long> expected = new LinkedHashMap<>();
        expected.put("post", 2L);
        expected.put("copy", 1L);
        expected.put("reply", 1L);
        expected.put("postpone", 0L);
        expected.put("suggest", 0L);

        assertEquals(expected, calculator.calculate(4, posts).typeDistribution());
    }

    @Test
    void unknownTypesAreAppended() {
        Map<String, Long> distribution = PostStatisticsCalculator.typeDistribution(List.of(
                post(1, "", "story", 0, 0, 0)));

        assertEquals(List.of("post", "copy", "reply", "postpone", "suggest", "story"),
                List.copyOf(distribution.keySet()));
    }

    @Test
    void previewTakesFirstLineAndTruncates() {
        assertEquals("Первая", PostStatisticsCalculator.preview("  Первая\nвторая"));
        assertEquals("", PostStatisticsCalculator.preview(null));
        String longText = "x".repeat(100);
        assertEquals("x".repeat(60) + "...", PostStatisticsCalculator.preview(longText));
    }

    @Test
    void previewNeverSplitsEmoji() {
        String text = "x".repeat(59) + "🔥🔥";

        String preview = PostStatisticsCalculator.preview(text);

        assertEquals("x".repeat(59) + "🔥...", preview);
        assertEquals(preview, new String(preview.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.charset.StandardCharsets.UTF_8), "строка корректно кодируется в UTF-8");
    }
}
