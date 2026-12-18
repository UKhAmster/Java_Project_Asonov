package org.example.dto;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.util.List;

import static org.example.TestFixtures.json;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DtoDeserializationTest {

    private final Gson gson = new Gson();

    private <T> VkResponse<T> parse(String fixture, Type payloadType) {
        Type type = TypeToken.getParameterized(VkResponse.class, payloadType).getType();
        return gson.fromJson(json(fixture), type);
    }

    @Test
    void parsesUserSearchResponse() {
        UserSearchResponse response = this.<UserSearchResponse>parse("users_search.json", UserSearchResponse.class).response();

        assertEquals(1834, response.count());
        assertEquals(3, response.items().size());
        UserSearchResult open = response.items().getFirst();
        assertAll(
                () -> assertEquals("Анна", open.firstName()),
                () -> assertEquals("Ростов-на-Дону", open.city().title()),
                () -> assertTrue(open.isOpenProfile()),
                () -> assertFalse(response.items().get(1).isOpenProfile(), "закрытый профиль"),
                () -> assertFalse(response.items().get(2).isOpenProfile(), "удалённая страница"));
    }

    @Test
    void parsesFriendsIgnoringUnknownFields() {
        FriendsResponse response = this.<FriendsResponse>parse("friends.json", FriendsResponse.class).response();

        List<Friend> friends = response.items();
        assertAll(
                () -> assertEquals(3, response.count()),
                () -> assertEquals("Москва", friends.get(0).city().title()),
                () -> assertTrue(friends.get(1).isClosed()),
                () -> assertNull(friends.get(1).city()),
                () -> assertTrue(friends.get(2).isDeactivated()));
    }

    @Test
    void parsesGroupsWithOptionalMembersCount() {
        GroupsResponse response = this.<GroupsResponse>parse("groups.json", GroupsResponse.class).response();

        assertEquals(15432, response.items().get(0).membersCount());
        assertEquals("java_club", response.items().get(0).screenName());
        assertNull(response.items().get(1).membersCount());
    }

    @Test
    void parsesWallPostsWithNestedCounters() {
        WallResponse response = this.<WallResponse>parse("wall.json", WallResponse.class).response();

        Post first = response.items().get(0);
        Post repost = response.items().get(1);
        assertAll(
                () -> assertEquals(250, response.count()),
                () -> assertEquals("post", first.postType()),
                () -> assertEquals(15, first.activity()),
                () -> assertEquals("copy", repost.postType()),
                () -> assertEquals(0, repost.commentsCount(), "отсутствующий счётчик = 0"),
                () -> assertEquals(0, repost.textLength()));
    }

    @Test
    void parsesUsersGetArray() {
        Type listOfUsers = new TypeToken<List<User>>() { }.getType();
        List<User> users = this.<List<User>>parse("users_get.json", listOfUsers).response();

        assertEquals("Павел Дуров", users.getFirst().fullName());
        assertEquals("Санкт-Петербург", users.getFirst().city().title());
    }

    @Test
    void parsesError() {
        VkResponse<FriendsResponse> response = parse("error.json", FriendsResponse.class);

        assertNull(response.response());
        assertEquals(5, response.error().errorCode());
        assertTrue(response.error().errorMsg().startsWith("User authorization failed"));
    }
}
