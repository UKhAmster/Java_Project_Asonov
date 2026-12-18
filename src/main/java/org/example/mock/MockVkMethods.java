package org.example.mock;

import org.example.mock.MockDictionaries.WeightedCity;
import org.example.mock.VkWorld.Community;
import org.example.mock.VkWorld.Profile;
import org.example.mock.VkWorld.WallPost;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Методы VK API поверх {@link VkWorld}. JSON собирается из Map, а не из DTO клиента,
 * чтобы ошибка в DTO не повторилась в заглушке.
 */
final class MockVkMethods {

    private final VkWorld world;

    MockVkMethods(VkWorld world) {
        this.world = world;
    }

    static final class MockApiError extends RuntimeException {
        final int code;

        MockApiError(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    Object call(String method, Map<String, String> params) {
        return switch (method) {
            case "users.get" -> usersGet(params);
            case "users.search" -> usersSearch(params);
            case "friends.get" -> friendsGet(params);
            case "groups.get" -> groupsGet(params);
            case "wall.get" -> wallGet(params);
            default -> throw new MockApiError(3, "Unknown method passed");
        };
    }

    // Методы

    private Object usersGet(Map<String, String> params) {
        Set<String> fields = fields(params);
        return Arrays.stream(required(params, "user_ids").split(","))
                .map(String::trim)
                .map(id -> parseLong("user_ids", id))
                .map(world::profile)
                .map(profile -> userJson(profile, fields))
                .toList();
    }

    private Object usersSearch(Map<String, String> params) {
        long cityId = optionalLong(params, "city", world.homeCity().id());
        int sex = (int) optionalLong(params, "sex", 0);
        int ageFrom = (int) optionalLong(params, "age_from", VkWorld.MIN_AGE);
        int ageTo = (int) optionalLong(params, "age_to", VkWorld.MAX_AGE);
        int birthMonth = (int) optionalLong(params, "birth_month", 0);
        int offset = (int) optionalLong(params, "offset", 0);
        int count = clamp(optionalLong(params, "count", 20), 1000);

        List<Profile> matches = cityId != world.homeCity().id() ? List.of() : world.residents().stream()
                .filter(profile -> !profile.isDeactivated())
                .filter(profile -> sex == 0 || profile.sex() == sex)
                .filter(profile -> profile.age() >= ageFrom && profile.age() <= ageTo)
                .filter(profile -> birthMonth == 0 || profile.birthMonth() == birthMonth)
                .toList();

        // Дальше 1000-го результата VK не отдаёт
        int visible = Math.min(matches.size(), 1000);
        Set<String> fields = fields(params);
        List<Object> items = matches.subList(Math.min(offset, visible), Math.min(offset + count, visible)).stream()
                .map(profile -> (Object) userJson(profile, fields))
                .toList();
        return page(matches.size(), items);
    }

    private Object friendsGet(Map<String, String> params) {
        Profile owner = accessibleProfile(params, "user_id");
        List<Long> friendIds = world.friendIds(owner);
        int offset = (int) optionalLong(params, "offset", 0);
        int count = clamp(optionalLong(params, "count", 5000), 5000);
        List<Long> pageIds = slice(friendIds, offset, count);

        Set<String> fields = fields(params);
        // Без fields VK отдаёт только id
        List<Object> items = fields.isEmpty()
                ? List.copyOf(pageIds)
                : pageIds.stream().map(id -> (Object) userJson(world.profile(id), fields)).toList();
        return page(friendIds.size(), items);
    }

    private Object groupsGet(Map<String, String> params) {
        Profile owner = accessibleProfile(params, "user_id");
        if (owner.groupsHidden()) {
            throw new MockApiError(260, "Access to the groups list is denied due to the user's privacy settings");
        }
        List<Community> groups = world.communitiesOf(owner);
        int offset = (int) optionalLong(params, "offset", 0);
        int count = clamp(optionalLong(params, "count", 1000), 1000);
        List<Community> pageGroups = slice(groups, offset, count);

        boolean extended = "1".equals(params.get("extended"));
        Set<String> fields = fields(params);
        List<Object> items = extended
                ? pageGroups.stream().map(group -> (Object) groupJson(group, fields)).toList()
                : pageGroups.stream().map(group -> (Object) group.id()).toList();
        return page(groups.size(), items);
    }

    private Object wallGet(Map<String, String> params) {
        Profile owner = accessibleProfile(params, "owner_id");
        int offset = (int) optionalLong(params, "offset", 0);
        int count = clamp(optionalLong(params, "count", 20), 100);
        int to = Math.min(owner.wallCount(), offset + count);

        List<Object> items = new java.util.ArrayList<>();
        for (int index = offset; index < to; index++) {
            items.add(postJson(world.wallPost(owner, index)));
        }
        return page(owner.wallCount(), items);
    }

    // JSON-объекты

    private static Map<String, Object> userJson(Profile profile, Set<String> fields) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", profile.id());
        if ("deleted".equals(profile.deactivated())) {
            json.put("first_name", "DELETED");
            json.put("last_name", "");
            json.put("deactivated", "deleted");
            return json;
        }
        json.put("first_name", profile.firstName());
        json.put("last_name", profile.lastName());
        if (profile.isDeactivated()) {
            json.put("deactivated", profile.deactivated());
            return json;
        }
        json.put("can_access_closed", !profile.closed());
        json.put("is_closed", profile.closed());
        if (fields.contains("city") && profile.city() != null) {
            json.put("city", cityJson(profile.city()));
        }
        if (fields.contains("photo_200")) {
            json.put("photo_200", "https://vk.com/images/camera_200.png");
        }
        if (fields.contains("sex")) {
            json.put("sex", profile.sex());
        }
        return json;
    }

    private static Map<String, Object> groupJson(Community group, Set<String> fields) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", group.id());
        json.put("name", group.name());
        json.put("screen_name", group.screenName());
        json.put("is_closed", group.isClosed());
        json.put("type", group.type());
        if (group.deactivated() != null) {
            json.put("deactivated", group.deactivated());
        }
        if (fields.contains("members_count") && group.membersCount() != null) {
            json.put("members_count", group.membersCount());
        }
        if (fields.contains("city") && group.city() != null) {
            json.put("city", cityJson(group.city()));
        }
        return json;
    }

    private static Map<String, Object> postJson(WallPost post) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", post.id());
        json.put("owner_id", post.ownerId());
        json.put("from_id", post.ownerId());
        json.put("date", post.date());
        json.put("post_type", post.postType());
        json.put("text", post.text());
        if ("copy".equals(post.postType())) {
            json.put("copy_history", List.of(Map.of("id", post.id() * 31, "owner_id", -10_000L, "text", "")));
        }
        json.put("comments", Map.of("count", post.comments(), "can_post", 1));
        json.put("likes", Map.of("count", post.likes(), "user_likes", 0, "can_like", 1));
        json.put("reposts", Map.of("count", post.reposts(), "user_reposted", 0));
        json.put("views", Map.of("count", post.views()));
        return json;
    }

    private static Map<String, Object> cityJson(WeightedCity city) {
        return Map.of("id", city.id(), "title", city.title());
    }

    private static Map<String, Object> page(int count, List<Object> items) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("count", count);
        json.put("items", items);
        return json;
    }

    // Хелперы

    /** Не удалён и не закрыт, иначе ошибка 18 или 30. */
    private Profile accessibleProfile(Map<String, String> params, String idParam) {
        Profile profile = world.profile(Math.abs(parseLong(idParam, required(params, idParam))));
        if (profile.isDeactivated()) {
            throw new MockApiError(18, "User was deleted or banned");
        }
        if (profile.closed()) {
            throw new MockApiError(30, "This profile is private");
        }
        return profile;
    }

    private static Set<String> fields(Map<String, String> params) {
        String fields = params.get("fields");
        if (fields == null || fields.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(fields.split(",")).map(String::trim).collect(Collectors.toSet());
    }

    private static String required(Map<String, String> params, String name) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            throw new MockApiError(100, "One of the parameters specified was missing or invalid: " + name + " is undefined");
        }
        return value;
    }

    private static long optionalLong(Map<String, String> params, String name, long defaultValue) {
        String value = params.get(name);
        return value == null || value.isBlank() ? defaultValue : parseLong(name, value);
    }

    private static long parseLong(String name, String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new MockApiError(100, "One of the parameters specified was missing or invalid: " + name + " not integer");
        }
    }

    private static int clamp(long requested, int max) {
        return (int) Math.max(0, Math.min(requested, max));
    }

    private static <T> List<T> slice(List<T> items, int offset, int count) {
        int from = Math.min(Math.max(offset, 0), items.size());
        return items.subList(from, Math.min(from + count, items.size()));
    }
}
