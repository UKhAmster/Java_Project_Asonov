package org.example.service;

import org.example.client.VkApiException;
import org.example.dto.Friend;
import org.example.dto.Group;
import org.example.dto.Post;
import org.example.stats.FriendStatisticsCalculator;
import org.example.stats.GroupStatisticsCalculator;
import org.example.stats.PostStatisticsCalculator;
import org.example.stats.model.FriendStats;
import org.example.stats.model.GroupStats;
import org.example.stats.model.PostStats;
import org.example.stats.model.ReportUser;
import org.example.stats.model.SearchSummary;
import org.example.stats.model.Statistics;
import org.example.stats.model.UserStatisticsReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Загружает друзей, группы и стену и строит отчёт. Скрытые разделы помечаются недоступными. */
public class StatisticsService {

    private static final Logger log = LoggerFactory.getLogger(StatisticsService.class);
    private static final String ACCESS_DENIED_REASON = "Нет доступа: раздел скрыт настройками приватности";

    private final VkApi api;
    private final FriendStatisticsCalculator friendCalculator;
    private final GroupStatisticsCalculator groupCalculator;
    private final PostStatisticsCalculator postCalculator;
    private final int friendsSampleSize;
    private final int wallPostsLimit;
    private final String dataSource;
    private final Clock clock;

    public StatisticsService(VkApi api,
                             FriendStatisticsCalculator friendCalculator,
                             GroupStatisticsCalculator groupCalculator,
                             PostStatisticsCalculator postCalculator,
                             int friendsSampleSize,
                             int wallPostsLimit,
                             String dataSource,
                             Clock clock) {
        this.api = api;
        this.friendCalculator = friendCalculator;
        this.groupCalculator = groupCalculator;
        this.postCalculator = postCalculator;
        this.friendsSampleSize = friendsSampleSize;
        this.wallPostsLimit = wallPostsLimit;
        this.dataSource = dataSource;
        this.clock = clock;
    }

    /** Отчёт и списки для CSV. knownFriendCounts: число друзей у первых N друзей. */
    public record Analysis(UserStatisticsReport report, List<Friend> friends, List<Group> groups,
                           Map<Long, Integer> knownFriendCounts) {
    }

    /** search равен null, если пользователь задан вручную. */
    public Analysis analyze(ReportUser user, SearchSummary search) {
        long userId = user.id();

        log.info("Загрузка друзей пользователя {}", userId);
        Optional<PagedResult<Friend>> friends = loadIfAccessible("friends", () -> api.getAllFriends(userId));
        Map<Long, Integer> sampleCounts = friends.map(f -> friendCountsOfFirst(f.items())).orElse(Map.of());
        FriendStats friendStats = friends
                .map(f -> friendCalculator.calculate(f.totalCount(), f.items(), friendsSampleSize,
                        List.copyOf(sampleCounts.values())))
                .orElseGet(() -> FriendStats.unavailable(ACCESS_DENIED_REASON));

        log.info("Загрузка сообществ пользователя {}", userId);
        Optional<PagedResult<Group>> groups = loadIfAccessible("groups", () -> api.getAllGroups(userId));
        GroupStats groupStats = groups
                .map(g -> groupCalculator.calculate(g.totalCount(), g.items()))
                .orElseGet(() -> GroupStats.unavailable(ACCESS_DENIED_REASON));

        log.info("Загрузка {} последних записей со стены {}", wallPostsLimit, userId);
        Optional<PagedResult<Post>> posts = loadIfAccessible("wall",
                () -> api.getLatestPosts(userId, wallPostsLimit));
        PostStats postStats = posts
                .map(p -> postCalculator.calculate(p.totalCount(), p.items()))
                .orElseGet(() -> PostStats.unavailable(ACCESS_DENIED_REASON));

        UserStatisticsReport report = new UserStatisticsReport(
                user,
                dataSource,
                search,
                new Statistics(friendStats, groupStats, postStats),
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));

        return new Analysis(report,
                friends.map(PagedResult::items).orElse(List.of()),
                groups.map(PagedResult::items).orElse(List.of()),
                sampleCounts);
    }

    /** Закрытые и удалённые пропускаются, поэтому значений может быть меньше N. */
    private Map<Long, Integer> friendCountsOfFirst(List<Friend> friends) {
        Map<Long, Integer> counts = new LinkedHashMap<>();
        friends.stream()
                .limit(friendsSampleSize)
                .filter(Friend::isOpenProfile)
                .forEach(friend -> api.findFriendsCount(friend.id())
                        .ifPresent(count -> counts.put(friend.id(), count)));
        log.info("Число друзей получено у {} из первых {} друзей", counts.size(), friendsSampleSize);
        return counts;
    }

    /** Пусто при ошибке доступа. */
    private <T> Optional<PagedResult<T>> loadIfAccessible(String section, Supplier<PagedResult<T>> loader) {
        try {
            return Optional.of(loader.get());
        } catch (VkApiException e) {
            if (!e.isAccessError()) {
                throw e;
            }
            log.warn("Раздел {} недоступен: {}", section, e.getMessage());
            return Optional.empty();
        }
    }
}
