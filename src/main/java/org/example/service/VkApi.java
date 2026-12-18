package org.example.service;

import org.example.client.VkApiException;
import org.example.dto.Friend;
import org.example.dto.FriendsResponse;
import org.example.dto.Group;
import org.example.dto.GroupsResponse;
import org.example.dto.Post;
import org.example.dto.User;
import org.example.dto.UserSearchResponse;
import org.example.dto.WallResponse;

import java.util.OptionalInt;

/** Методы VK API, нужные приложению. В тестах подменяется заглушкой. */
public interface VkApi {

    /** Максимальный count каждого метода. */
    int USERS_SEARCH_MAX_COUNT = 1000;
    int FRIENDS_GET_MAX_COUNT = 5000;
    int GROUPS_GET_MAX_COUNT = 1000;
    int WALL_GET_MAX_COUNT = 100;

    User getUser(long userId);

    /** offset + count ≤ 1000. */
    UserSearchResponse searchUsers(UserSearchQuery query, int offset, int count);

    FriendsResponse getFriends(long userId, int offset, int count);

    /** friends.get с count=1. */
    int getFriendsCount(long userId);

    GroupsResponse getGroups(long userId, int offset, int count);

    WallResponse getWall(long ownerId, int offset, int count);

    default PagedResult<Friend> getAllFriends(long userId) {
        return Pagination.fetchAll((offset, count) -> getFriends(userId, offset, count),
                FRIENDS_GET_MAX_COUNT, Integer.MAX_VALUE);
    }

    default PagedResult<Group> getAllGroups(long userId) {
        return Pagination.fetchAll((offset, count) -> getGroups(userId, offset, count),
                GROUPS_GET_MAX_COUNT, Integer.MAX_VALUE);
    }

    default PagedResult<Post> getLatestPosts(long ownerId, int limit) {
        return Pagination.fetchAll((offset, count) -> getWall(ownerId, offset, count),
                WALL_GET_MAX_COUNT, limit);
    }

    /** Пусто, если профиль закрыт или удалён. */
    default OptionalInt findFriendsCount(long userId) {
        try {
            return OptionalInt.of(getFriendsCount(userId));
        } catch (VkApiException e) {
            if (e.isAccessError()) {
                return OptionalInt.empty();
            }
            throw e;
        }
    }
}
