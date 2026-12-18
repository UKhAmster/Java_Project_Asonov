package org.example.service;

import org.example.client.VkApiException;
import org.example.stats.FriendStatisticsCalculator;
import org.example.stats.GroupStatisticsCalculator;
import org.example.stats.PostStatisticsCalculator;
import org.example.stats.model.ReportUser;
import org.example.stats.model.UserStatisticsReport;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.example.TestData.deactivatedFriend;
import static org.example.TestData.friend;
import static org.example.TestData.group;
import static org.example.TestData.post;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatisticsServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2025-10-13T14:23:45.678Z"), ZoneOffset.UTC);

    private final FakeVkApi api = new FakeVkApi();

    private StatisticsService service(int sampleSize) {
        return new StatisticsService(api, new FriendStatisticsCalculator(5), new GroupStatisticsCalculator(10),
                new PostStatisticsCalculator(3), sampleSize, 100, "vk", CLOCK);
    }

    @Test
    void buildsFullReport() {
        api.friends = List.of(friend(1, "Москва", false), friend(2, "Москва", true),
                deactivatedFriend(3), friend(4, "Казань", false));
        api.friendCounts = Map.of(1L, 10, 4L, 30);
        api.groups = List.of(group(10, "A", 5), group(11, "B", 15));
        api.posts = List.of(post(1, "text", "post", 1, 1, 1));

        StatisticsService.Analysis analysis = service(3).analyze(ReportUser.of(42, "Иван", "Иванов"), null);
        UserStatisticsReport report = analysis.report();

        assertEquals(LocalDateTime.of(2025, 10, 13, 14, 23, 45), report.generatedAt());
        assertEquals(4, report.statistics().friends().total());
        // Из первых трёх открыт только id 1
        assertEquals(1, report.statistics().friends().firstFriendsAverage().counted());
        assertEquals(10.0, report.statistics().friends().firstFriendsAverage().average());
        assertEquals(Map.of(1L, 10), analysis.knownFriendCounts());
        assertEquals(10.0, report.statistics().groups().averageMembers());
        assertEquals(3.0, report.statistics().posts().averageActivity());
        assertEquals(2, analysis.groups().size());
    }

    @Test
    void privateSectionsAreMarkedUnavailable() {
        api.groupsErrorCode = VkApiException.GROUPS_LIST_PRIVATE;
        api.wallErrorCode = VkApiException.ACCESS_DENIED;

        UserStatisticsReport report = service(50).analyze(ReportUser.of(42, "Иван", "Иванов"), null).report();

        assertTrue(report.statistics().friends().available());
        assertFalse(report.statistics().groups().available());
        assertFalse(report.statistics().posts().available());
    }

    @Test
    void nonAccessErrorsArePropagated() {
        api.groupsErrorCode = VkApiException.AUTHORIZATION_FAILED;

        assertThrows(VkApiException.class,
                () -> service(50).analyze(ReportUser.of(42, "Иван", "Иванов"), null));
    }
}
