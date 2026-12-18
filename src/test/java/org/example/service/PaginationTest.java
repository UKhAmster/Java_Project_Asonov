package org.example.service;

import org.example.TestData;
import org.example.dto.Post;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaginationTest {

    private final FakeVkApi api = new FakeVkApi();

    @Test
    void loadsAllPagesUntilTotalCount() {
        api.friends = IntStream.range(0, 12_000).mapToObj(i -> TestData.friend(i, null, false)).toList();

        PagedResult<?> result = api.getAllFriends(1);

        assertEquals(12_000, result.items().size());
        assertEquals(12_000, result.totalCount());
        assertEquals(List.of(
                "friends.get offset=0 count=5000",
                "friends.get offset=5000 count=5000",
                "friends.get offset=10000 count=5000"), api.calls);
    }

    @Test
    void respectsLimit() {
        api.posts = IntStream.range(0, 250).mapToObj(i -> TestData.post(i, "", "post", 0, 0, 0)).toList();

        PagedResult<Post> result = api.getLatestPosts(1, 100);

        assertEquals(100, result.items().size());
        assertEquals(250, result.totalCount());
        assertEquals(List.of("wall.get offset=0 count=100"), api.calls);
    }

    @Test
    void stopsOnEmptyList() {
        PagedResult<?> result = api.getAllFriends(1);

        assertEquals(0, result.items().size());
        assertEquals(1, api.calls.size());
    }
}
