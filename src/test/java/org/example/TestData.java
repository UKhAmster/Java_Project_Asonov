package org.example;

import org.example.dto.City;
import org.example.dto.Counter;
import org.example.dto.Friend;
import org.example.dto.Group;
import org.example.dto.Post;
import org.example.dto.UserSearchResult;

public final class TestData {

    private TestData() {
    }

    public static Friend friend(long id, String city, boolean closed) {
        return new Friend(id, "Имя" + id, "Фамилия" + id, city == null ? null : new City(id, city),
                closed, !closed, null);
    }

    public static Friend deactivatedFriend(long id) {
        return new Friend(id, "DELETED", "", null, false, false, "deleted");
    }

    public static Group group(long id, String name, Integer members) {
        return new Group(id, name, "club" + id, 0, "group", members, null, null);
    }

    public static Post post(long id, String text, String type, int likes, int reposts, int comments) {
        return new Post(id, 1, 1, 0, text, type, new Counter(likes), new Counter(reposts), new Counter(comments), null);
    }

    public static UserSearchResult searchResult(long id, boolean closed) {
        return new UserSearchResult(id, "Имя" + id, "Фамилия" + id, null, closed, !closed, null);
    }
}
