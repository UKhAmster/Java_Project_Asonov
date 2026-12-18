package org.example.mock;

import org.example.client.VkApiClient;
import org.example.client.VkApiException;
import org.example.config.AppConfig;
import org.example.dto.FriendsResponse;
import org.example.dto.UserSearchResult;
import org.example.service.CandidateSelector;
import org.example.service.ProgressListener;
import org.example.service.StatisticsService;
import org.example.service.UserCollector;
import org.example.service.UserSearchQuery;
import org.example.service.VkApiService;
import org.example.stats.FriendStatisticsCalculator;
import org.example.stats.GroupStatisticsCalculator;
import org.example.stats.PostStatisticsCalculator;
import org.example.stats.model.ReportUser;
import org.example.stats.model.UserStatisticsReport;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Клиент и сервисы против заглушки VK. */
class MockVkServerTest {

    private static MockVkServer server;
    private static AppConfig config;
    private static VkApiService api;

    @BeforeAll
    static void start() throws IOException {
        Properties properties = new Properties();
        properties.setProperty("mock.population", "30000");
        AppConfig base = AppConfig.of(properties);
        server = MockVkServer.start(0, base);
        config = base.withOverrides(Map.of(
                "vk.api.base-url", server.baseUrl(),
                "vk.api.token", "test-token",
                "vk.api.request-delay-ms", "0",
                "vk.api.max-retries", "0"));
        api = new VkApiService(new VkApiClient(config));
    }

    @AfterAll
    static void stop() {
        server.close();
    }

    @Test
    void searchIsCappedAtOneThousandResults() {
        var page = api.searchUsers(UserSearchQuery.inCity(119), 900, 1000);

        assertTrue(page.count() > 1000, "всего жителей: " + page.count());
        assertEquals(100, page.items().size(), "offset 900 + count 1000 обрезается до 1000-го результата");
    }

    @Test
    void friendsCountMatchesFullList() {
        UserSearchResult open = api.searchUsers(UserSearchQuery.inCity(119), 0, 100).items().stream()
                .filter(UserSearchResult::isOpenProfile)
                .findFirst().orElseThrow();

        FriendsResponse friends = api.getFriends(open.id(), 0, 5000);

        assertEquals(api.getFriendsCount(open.id()), friends.count());
        assertEquals(friends.count(), friends.items().size());
    }

    @Test
    void closedProfileReturnsPrivateError() {
        UserSearchResult closed = api.searchUsers(UserSearchQuery.inCity(119), 0, 100).items().stream()
                .filter(UserSearchResult::isClosed)
                .findFirst().orElseThrow();

        VkApiException error = assertThrows(VkApiException.class, () -> api.getFriendsCount(closed.id()));
        assertEquals(VkApiException.PRIVATE_PROFILE, error.errorCode());
    }

    @Test
    void fullScenarioWorksEndToEnd() {
        List<UserSearchResult> users = new UserCollector(api, 14, 80).collect(119, 5000, ProgressListener.NONE);
        assertTrue(users.size() >= 5000, "собрано: " + users.size());

        CandidateSelector.Selection selection = new CandidateSelector(api)
                .selectMostFriended(users, 500, ProgressListener.NONE).orElseThrow();
        UserSearchResult user = selection.user();

        StatisticsService service = new StatisticsService(api, new FriendStatisticsCalculator(5),
                new GroupStatisticsCalculator(10), new PostStatisticsCalculator(3), 50, 100,
                "mock (seed=42)", Clock.systemDefaultZone());
        UserStatisticsReport report = service.analyze(
                ReportUser.of(user.id(), user.firstName(), user.lastName()), null).report();

        assertTrue(report.isSynthetic());
        assertEquals(selection.friendsCount(), report.statistics().friends().total());
        assertEquals(5, report.statistics().friends().topCities().size());
        assertTrue(report.statistics().friends().firstFriendsAverage().counted() > 0);
        if (report.statistics().posts().available()) {
            assertTrue(report.statistics().posts().analyzed() <= 100);
        }
    }

    @Test
    void requestWithoutTokenIsRejected() throws Exception {
        var client = java.net.http.HttpClient.newHttpClient();
        var request = java.net.http.HttpRequest.newBuilder(
                java.net.URI.create(server.baseUrl() + "users.get?user_ids=1&v=5.199")).build();

        String body = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString()).body();

        assertTrue(body.contains("\"error_code\":5"), body);
    }
}
