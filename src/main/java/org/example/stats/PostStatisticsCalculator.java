package org.example.stats;

import org.example.dto.Post;
import org.example.stats.model.PostStats;
import org.example.stats.model.PostSummary;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Статистика по записям (п. 3.3). */
public class PostStatisticsCalculator {

    /** Выводятся всегда, даже с нулём. */
    static final List<String> KNOWN_POST_TYPES = List.of("post", "copy", "reply", "postpone", "suggest");
    private static final String UNKNOWN_POST_TYPE = "unknown";
    private static final int PREVIEW_LENGTH = 60;

    private final int topPostsLimit;

    public PostStatisticsCalculator(int topPostsLimit) {
        this.topPostsLimit = topPostsLimit;
    }

    public PostStats calculate(int totalOnWall, List<Post> posts) {
        double averageActivity = posts.stream().mapToInt(Post::activity).average().orElse(0);
        double averageTextLength = posts.stream().mapToInt(Post::textLength).average().orElse(0);

        List<PostSummary> top = posts.stream()
                .sorted(Comparator.comparingInt(Post::activity).reversed())
                .limit(topPostsLimit)
                .map(PostStatisticsCalculator::toSummary)
                .toList();

        return new PostStats(
                true,
                null,
                posts.size(),
                totalOnWall,
                MathUtils.round(averageActivity),
                top,
                MathUtils.round(averageTextLength),
                typeDistribution(posts));
    }

    /** Сначала известные типы, затем прочие. */
    static Map<String, Long> typeDistribution(List<Post> posts) {
        Map<String, Long> actual = posts.stream()
                .collect(Collectors.groupingBy(
                        post -> Objects.requireNonNullElse(post.postType(), UNKNOWN_POST_TYPE),
                        Collectors.counting()));

        Map<String, Long> distribution = new LinkedHashMap<>();
        KNOWN_POST_TYPES.forEach(type -> distribution.put(type, actual.getOrDefault(type, 0L)));
        actual.forEach(distribution::putIfAbsent);
        return distribution;
    }

    private static PostSummary toSummary(Post post) {
        return new PostSummary(post.id(), preview(post.text()),
                post.likesCount(), post.repostsCount(), post.commentsCount(), post.activity());
    }

    /** Режем по code points, чтобы не разрезать эмодзи. */
    static String preview(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String firstLine = text.strip().lines().findFirst().orElse("");
        if (firstLine.codePointCount(0, firstLine.length()) <= PREVIEW_LENGTH) {
            return firstLine;
        }
        int cut = firstLine.offsetByCodePoints(0, PREVIEW_LENGTH);
        return firstLine.substring(0, cut).stripTrailing() + "...";
    }
}
