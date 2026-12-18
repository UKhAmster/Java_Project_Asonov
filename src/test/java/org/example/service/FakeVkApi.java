package org.example.service;

import org.example.client.VkApiException;
import org.example.dto.Friend;
import org.example.dto.FriendsResponse;
import org.example.dto.Group;
import org.example.dto.GroupsResponse;
import org.example.dto.Post;
import org.example.dto.User;
import org.example.dto.UserSearchResponse;
import org.example.dto.UserSearchResult;
import org.example.dto.WallResponse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** VkApi в памяти с журналом вызовов. */
public class FakeVkApi implements VkApi {

    public Function<UserSearchQuery, List<UserSearchResult>> searchData = query -> List.of();
    public Map<Long, Integer> friendCounts = new HashMap<>();
    public List<Friend> friends = List.of();
    public List<Group> groups = List.of();
    public List<Post> posts = List.of();
    public Integer groupsErrorCode;
    public Integer wallErrorCode;

    public final List<UserSearchQuery> searchQueries = new ArrayList<>();
    public final List<String> calls = new ArrayList<>();

    @Override
    public User getUser(long userId) {
        return new User(userId, "Имя", "Фамилия", null, null, false, true, null);
    }

    @Override
    public UserSearchResponse searchUsers(UserSearchQuery query, int offset, int count) {
        searchQueries.add(query);
        List<UserSearchResult> all = searchData.apply(query);
        return new UserSearchResponse(all.size(), page(all, offset, count));
    }

    @Override
    public FriendsResponse getFriends(long userId, int offset, int count) {
        calls.add("friends.get offset=" + offset + " count=" + count);
        return new FriendsResponse(friends.size(), page(friends, offset, count));
    }

    @Override
    public int getFriendsCount(long userId) {
        calls.add("friends.get count user=" + userId);
        Integer count = friendCounts.get(userId);
        if (count == null) {
            throw new VkApiException("friends.get", VkApiException.PRIVATE_PROFILE, "This profile is private");
        }
        return count;
    }

    @Override
    public GroupsResponse getGroups(long userId, int offset, int count) {
        if (groupsErrorCode != null) {
            throw new VkApiException("groups.get", groupsErrorCode, "error");
        }
        return new GroupsResponse(groups.size(), page(groups, offset, count));
    }

    @Override
    public WallResponse getWall(long ownerId, int offset, int count) {
        if (wallErrorCode != null) {
            throw new VkApiException("wall.get", wallErrorCode, "error");
        }
        calls.add("wall.get offset=" + offset + " count=" + count);
        return new WallResponse(posts.size(), page(posts, offset, count));
    }

    private static <T> List<T> page(List<T> all, int offset, int count) {
        int from = Math.min(offset, all.size());
        int to = Math.min(from + count, all.size());
        return all.subList(from, to);
    }
}
