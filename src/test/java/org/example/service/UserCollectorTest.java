package org.example.service;

import org.example.TestData;
import org.example.dto.UserSearchResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserCollectorTest {

    private final FakeVkApi api = new FakeVkApi();

    /** id зависит от сегмента, чтобы сегменты не пересекались. */
    private static List<UserSearchResult> users(UserSearchQuery query, int size) {
        long base = query.age() * 1_000_000L + query.sex() * 100_000L
                + (query.birthMonth() == null ? 0 : query.birthMonth() * 5_000L);
        return LongStream.range(0, size).mapToObj(i -> TestData.searchResult(base + i, false)).toList();
    }

    @Test
    void collectsMoreThanOneThousandUsingSegments() {
        api.searchData = query -> users(query, 400);

        List<UserSearchResult> result = new UserCollector(api, 18, 30).collect(119, 5000, ProgressListener.NONE);

        assertTrue(result.size() >= 5000);
        assertEquals(5200, result.size(), "останавливаемся после сегмента, где достигнута цель");
        assertEquals(13, api.searchQueries.size());
        assertEquals(1, api.searchQueries.get(0).sex());
        assertEquals(2, api.searchQueries.get(1).sex());
        assertEquals(18, api.searchQueries.get(1).age());
    }

    @Test
    void splitsLargeSegmentByBirthMonth() {
        // В сегменте 3000, VK отдаёт 1000. В каждом месяце по 250
        api.searchData = query -> query.birthMonth() == null ? users(query, 3000) : users(query, 250);

        List<UserSearchResult> result = new UserCollector(api, 20, 20).collect(119, 100_000, ProgressListener.NONE);

        // 2 пола × (1 + 12 месяцев)
        assertEquals(26, api.searchQueries.size());
        assertEquals(2 * (1000 + 12 * 250), result.size());
    }

    @Test
    void deduplicatesUsersById() {
        api.searchData = query -> List.of(TestData.searchResult(1, false), TestData.searchResult(2, false));

        List<UserSearchResult> result = new UserCollector(api, 20, 22).collect(119, 5000, ProgressListener.NONE);

        assertEquals(2, result.size());
    }

    @Test
    void passesCityAndExactAgeToQuery() {
        new UserCollector(api, 25, 25).collect(119, 10, ProgressListener.NONE);

        UserSearchQuery query = api.searchQueries.getFirst();
        assertEquals(119L, query.toParams().get("city"));
        assertEquals(25, query.toParams().get("age_from"));
        assertEquals(25, query.toParams().get("age_to"));
    }
}
