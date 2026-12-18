package org.example.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.example.TestData.searchResult;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CandidateSelectorTest {

    private final FakeVkApi api = new FakeVkApi();
    private final CandidateSelector selector = new CandidateSelector(api);

    @Test
    void picksOpenProfileWithMostFriends() {
        api.friendCounts = Map.of(1L, 100, 3L, 900, 4L, 50);
        // 2 закрыт, его не проверяем. 5 в поиске открыт, но friends.get вернёт ошибку 30
        var users = List.of(searchResult(1, false), searchResult(2, true), searchResult(3, false),
                searchResult(4, false), searchResult(5, false));

        CandidateSelector.Selection selection =
                selector.selectMostFriended(users, 0, ProgressListener.NONE).orElseThrow();

        assertEquals(3, selection.user().id());
        assertEquals(900, selection.friendsCount());
        assertEquals(4, selection.openProfiles());
        assertEquals(3, selection.checkedProfiles());
        assertTrue(api.calls.stream().noneMatch(call -> call.endsWith("user=2")));
    }

    @Test
    void respectsCandidateLimit() {
        api.friendCounts = Map.of(1L, 10, 2L, 20, 3L, 30);
        var users = List.of(searchResult(1, false), searchResult(2, false), searchResult(3, false));

        var selection = selector.selectMostFriended(users, 2, ProgressListener.NONE).orElseThrow();

        assertEquals(2, selection.user().id());
        assertEquals(2, api.calls.size());
    }

    @Test
    void emptyWhenNoOpenProfiles() {
        assertTrue(selector.selectMostFriended(List.of(searchResult(1, true)), 0, ProgressListener.NONE).isEmpty());
    }
}
