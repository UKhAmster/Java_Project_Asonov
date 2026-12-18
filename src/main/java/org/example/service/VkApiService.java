package org.example.service;

import com.google.gson.reflect.TypeToken;
import org.example.client.VkApiClient;
import org.example.client.VkClientException;
import org.example.dto.FriendsResponse;
import org.example.dto.GroupsResponse;
import org.example.dto.User;
import org.example.dto.UserSearchResponse;
import org.example.dto.WallResponse;

import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Имена и параметры методов VK API. Запросы отправляет {@link VkApiClient}. */
public class VkApiService implements VkApi {

    private static final Type USER_LIST_TYPE = new TypeToken<List<User>>() { }.getType();

    private static final String USER_FIELDS = "city,photo_200";
    private static final String SEARCH_FIELDS = "city";
    private static final String FRIEND_FIELDS = "city";
    private static final String GROUP_FIELDS = "members_count,city";

    private final VkApiClient client;

    public VkApiService(VkApiClient client) {
        this.client = client;
    }

    /** https://dev.vk.com/ru/method/users.get */
    @Override
    public User getUser(long userId) {
        List<User> users = client.call("users.get",
                Map.of("user_ids", userId, "fields", USER_FIELDS), USER_LIST_TYPE);
        if (users == null || users.isEmpty()) {
            throw new VkClientException("Пользователь " + userId + " не найден");
        }
        return users.getFirst();
    }

    /** https://dev.vk.com/ru/method/users.search (нужен токен пользователя) */
    @Override
    public UserSearchResponse searchUsers(UserSearchQuery query, int offset, int count) {
        Map<String, Object> params = query.toParams();
        params.put("offset", offset);
        params.put("count", count);
        params.put("fields", SEARCH_FIELDS);
        return client.call("users.search", params, UserSearchResponse.class);
    }

    /** https://dev.vk.com/ru/method/friends.get */
    @Override
    public FriendsResponse getFriends(long userId, int offset, int count) {
        return client.call("friends.get", params(
                "user_id", userId,
                "offset", offset,
                "count", count,
                "fields", FRIEND_FIELDS), FriendsResponse.class);
    }

    @Override
    public int getFriendsCount(long userId) {
        CountOnly result = client.call("friends.get", params(
                "user_id", userId,
                "count", 1), CountOnly.class);
        return result.count();
    }

    /** https://dev.vk.com/ru/method/groups.get */
    @Override
    public GroupsResponse getGroups(long userId, int offset, int count) {
        return client.call("groups.get", params(
                "user_id", userId,
                "extended", 1,
                "fields", GROUP_FIELDS,
                "offset", offset,
                "count", count), GroupsResponse.class);
    }

    /** https://dev.vk.com/ru/method/wall.get */
    @Override
    public WallResponse getWall(long ownerId, int offset, int count) {
        return client.call("wall.get", params(
                "owner_id", ownerId,
                "filter", "all",
                "offset", offset,
                "count", count), WallResponse.class);
    }

    private static Map<String, Object> params(Object... keyValues) {
        Map<String, Object> params = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            params.put((String) keyValues[i], keyValues[i + 1]);
        }
        return params;
    }

    /** Без fields в items лежат id, а нужен только count. */
    private record CountOnly(int count) {
    }
}
