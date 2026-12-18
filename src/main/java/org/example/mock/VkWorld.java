package org.example.mock;

import org.example.mock.MockDictionaries.WeightedCity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Синтетический VK. Данные пользователя вычисляются из seed и id, поэтому повторный
 * запрос возвращает то же самое, а count всегда совпадает с длиной списка.
 */
final class VkWorld {

    static final int MIN_AGE = 14;
    static final int MAX_AGE = 80;
    static final int MAX_FRIENDS = 10_000;

    private static final long MIN_USER_ID = 1_000_000L;
    private static final long USER_ID_RANGE = 899_000_000L;
    private static final int GROUP_CATALOG_SIZE = 500;

    private static final double CLOSED_SHARE = 0.32;
    private static final double DEACTIVATED_SHARE = 0.02;
    private static final double HIDDEN_GROUPS_SHARE = 0.12;
    private static final double RESIDENT_FRIEND_SHARE = 0.45;
    private static final double NO_CITY_SHARE = 0.18;

    /** city равен null, если город не указан. */
    record Profile(long id, String firstName, String lastName, int sex, int age, int birthMonth,
                   WeightedCity city, boolean closed, String deactivated,
                   int friendsCount, int groupsCount, boolean groupsHidden, int wallCount) {

        boolean isDeactivated() {
            return deactivated != null;
        }
    }

    /** У заблокированных membersCount равен null. */
    record Community(long id, String name, String screenName, int isClosed, String type,
                     Integer membersCount, WeightedCity city, String deactivated) {
    }

    record WallPost(long id, long ownerId, long date, String text, String postType,
                    int likes, int reposts, int comments, int views) {
    }

    private final long seed;
    private final WeightedCity homeCity;
    private final List<Profile> residents;
    private final Map<Long, Profile> residentsById;
    private final List<Community> communities;
    private final double[] communityCumulativeWeights;
    private final long wallReferenceTime;

    VkWorld(long seed, int population, long homeCityId, String homeCityName) {
        this.seed = seed;
        this.homeCity = new WeightedCity(homeCityId, homeCityName, 0);
        this.residents = generateResidents(population);
        this.residentsById = new HashMap<>();
        residents.forEach(profile -> residentsById.put(profile.id(), profile));
        this.communities = generateCommunities();
        this.communityCumulativeWeights = cumulativeWeights(communities);
        this.wallReferenceTime = Instant.now().getEpochSecond();
    }

    WeightedCity homeCity() {
        return homeCity;
    }

    List<Profile> residents() {
        return residents;
    }

    /** Житель города, а для остальных id профиль генерируется на лету. */
    Profile profile(long userId) {
        Profile resident = residentsById.get(userId);
        return resident != null ? resident : generateProfile(userId, random("user", userId), false);
    }

    List<Long> friendIds(Profile owner) {
        RandomGenerator random = random("friends", owner.id());
        Set<Long> friends = new LinkedHashSet<>();
        while (friends.size() < owner.friendsCount()) {
            long friendId = random.nextDouble() < RESIDENT_FRIEND_SHARE
                    ? residents.get(random.nextInt(residents.size())).id()
                    : randomUserId(random);
            if (friendId != owner.id()) {
                friends.add(friendId);
            }
        }
        return new ArrayList<>(friends);
    }

    /** Популярные сообщества выпадают чаще. */
    List<Community> communitiesOf(Profile owner) {
        RandomGenerator random = random("groups", owner.id());
        int target = Math.min(owner.groupsCount(), communities.size());
        Set<Community> result = new LinkedHashSet<>();
        // Лимит попыток, чтобы не зациклиться
        for (int attempt = 0; result.size() < target && attempt < target * 20; attempt++) {
            result.add(communities.get(weightedCommunityIndex(random)));
        }
        return new ArrayList<>(result);
    }

    /** index 0 у самой свежей. */
    WallPost wallPost(Profile owner, int index) {
        RandomGenerator random = random("post", owner.id() * 100_003L + index);
        // Запись раз в 1–6 дней
        long averageGap = 86_400L * (1 + Math.floorMod(owner.id(), 6));
        long date = wallReferenceTime - index * averageGap - random.nextLong(averageGap);

        double roll = random.nextDouble();
        String type = roll < 0.74 ? "post" : roll < 0.95 ? "copy" : "reply";
        String text = switch (type) {
            case "copy" -> random.nextDouble() < 0.7 ? "" : MockDictionaries.pick(random, MockDictionaries.POST_ENDINGS).strip();
            case "reply" -> MockDictionaries.pick(random, MockDictionaries.POST_BODIES);
            default -> postText(random);
        };

        // Чем больше друзей, тем больше реакций. Изредка пост набирает намного больше обычного
        double base = 1.5 + owner.friendsCount() * 0.025;
        int likes = (int) Math.round(base * Math.exp(0.9 * random.nextGaussian()));
        if (random.nextDouble() < 0.02) {
            likes *= 8;
        }
        int reposts = (int) Math.round(likes * random.nextDouble(0, 0.15));
        int comments = (int) Math.round(likes * random.nextDouble(0, 0.12));
        int views = likes * (15 + random.nextInt(30)) + random.nextInt(50);
        return new WallPost(index + 1L, owner.id(), date, text, type, likes, reposts, comments, views);
    }

    // Генерация

    private List<Profile> generateResidents(int population) {
        Set<Long> usedIds = new HashSet<>();
        List<Profile> result = new ArrayList<>(population);
        RandomGenerator idRandom = random("resident-ids", 0);
        for (int i = 0; i < population; i++) {
            long id;
            do {
                id = randomUserId(idRandom);
            } while (!usedIds.add(id));
            result.add(generateProfile(id, random("resident", id), true));
        }
        return List.copyOf(result);
    }

    private Profile generateProfile(long id, RandomGenerator random, boolean resident) {
        int sex = random.nextBoolean() ? 1 : 2;
        boolean female = sex == 1;
        String firstName = MockDictionaries.pick(random, female ? MockDictionaries.FEMALE_NAMES : MockDictionaries.MALE_NAMES);
        String lastName = MockDictionaries.surname(random, female);
        int age = sampleAge(random);
        int birthMonth = 1 + random.nextInt(12);

        WeightedCity city;
        if (resident) {
            city = homeCity;
        } else if (random.nextDouble() < NO_CITY_SHARE) {
            city = null;
        } else {
            city = MockDictionaries.weightedCity(random, MockDictionaries.FRIEND_CITIES);
        }

        String deactivated = random.nextDouble() < DEACTIVATED_SHARE
                ? (random.nextBoolean() ? "deleted" : "banned")
                : null;
        boolean closed = deactivated == null && random.nextDouble() < CLOSED_SHARE;

        return new Profile(id, firstName, lastName, sex, age, birthMonth, city, closed, deactivated,
                deactivated == null ? sampleFriendsCount(random) : 0,
                logNormal(random, 35, 1.0, 0, 2_000),
                random.nextDouble() < HIDDEN_GROUPS_SHARE,
                random.nextDouble() < 0.05 ? 0 : logNormal(random, 80, 1.2, 0, 8_000));
    }

    /** Пик в 25–35 лет. */
    private static int sampleAge(RandomGenerator random) {
        while (true) {
            int age = MIN_AGE + random.nextInt(MAX_AGE - MIN_AGE + 1);
            double weight = Math.exp(-Math.pow((age - 30) / 13.0, 2)) + 0.04;
            if (random.nextDouble() * 1.04 < weight) {
                return age;
            }
        }
    }

    /** Медиана ~110, редкие профили до 10 000. */
    private static int sampleFriendsCount(RandomGenerator random) {
        if (random.nextDouble() < 0.004) {
            return 3_000 + random.nextInt(MAX_FRIENDS - 3_000);
        }
        return logNormal(random, 110, 1.05, 0, MAX_FRIENDS);
    }

    private List<Community> generateCommunities() {
        RandomGenerator random = random("communities", 0);
        String cityName = homeCity.title();
        List<Community> result = new ArrayList<>(GROUP_CATALOG_SIZE);

        List<String> names = new ArrayList<>();
        MockDictionaries.LOCAL_GROUP_TEMPLATES.forEach(template -> names.add(template.formatted(cityName)));
        names.addAll(MockDictionaries.LOCAL_GROUP_NAMES);
        names.addAll(MockDictionaries.GLOBAL_GROUPS);
        int localCount = MockDictionaries.LOCAL_GROUP_TEMPLATES.size() + MockDictionaries.LOCAL_GROUP_NAMES.size();

        int predefinedCount = names.size();
        // Остальные названия собираются из темы и суффикса
        List<String> generated = new ArrayList<>();
        MockDictionaries.TOPICS.forEach(topic -> MockDictionaries.TOPIC_SUFFIXES
                .forEach(suffix -> generated.add(topic + " " + suffix)));
        java.util.Collections.shuffle(generated, new java.util.Random(random.nextLong()));
        names.addAll(generated);

        for (int i = 0; result.size() < Math.min(GROUP_CATALOG_SIZE, names.size()); i++) {
            boolean predefined = i < predefinedCount;
            String name = names.get(i);
            boolean local = predefined && i < localCount;
            boolean global = predefined && !local;

            long id = 10_000L + i * 7_919L;
            int members = global ? logNormal(random, 900_000, 1.0, 50_000, 15_000_000)
                    : local ? logNormal(random, 40_000, 1.0, 1_000, 900_000)
                    : logNormal(random, 6_000, 1.8, 5, 5_000_000);
            String deactivated = !predefined && random.nextDouble() < 0.01 ? "banned" : null;
            double typeRoll = random.nextDouble();
            String type = typeRoll < 0.55 ? "page" : typeRoll < 0.97 ? "group" : "event";
            int isClosed = "group".equals(type) && random.nextDouble() < 0.1 ? 1 : 0;

            result.add(new Community(id, name, "club" + id, isClosed, type,
                    deactivated == null ? members : null,
                    local ? homeCity : null,
                    deactivated));
        }
        return List.copyOf(result);
    }

    private static double[] cumulativeWeights(List<Community> communities) {
        double[] cumulative = new double[communities.size()];
        double sum = 0;
        for (int i = 0; i < communities.size(); i++) {
            Integer members = communities.get(i).membersCount();
            sum += Math.sqrt(members == null ? 1 : members + 1.0);
            cumulative[i] = sum;
        }
        return cumulative;
    }

    private int weightedCommunityIndex(RandomGenerator random) {
        double point = random.nextDouble(communityCumulativeWeights[communityCumulativeWeights.length - 1]);
        int index = java.util.Arrays.binarySearch(communityCumulativeWeights, point);
        return index >= 0 ? index : -index - 1;
    }

    private static String postText(RandomGenerator random) {
        StringBuilder text = new StringBuilder();
        int sentences = 1 + random.nextInt(3);
        for (int i = 0; i < sentences; i++) {
            if (i > 0) {
                text.append(random.nextDouble() < 0.3 ? "\n" : " ");
            }
            if (random.nextBoolean()) {
                text.append(MockDictionaries.pick(random, MockDictionaries.POST_OPENINGS)).append(' ');
            }
            String body = MockDictionaries.pick(random, MockDictionaries.POST_BODIES);
            text.append(Character.toUpperCase(body.charAt(0))).append(body.substring(1));
            if (!body.endsWith("?") && !body.endsWith("!")) {
                text.append('.');
            }
        }
        return text.append(MockDictionaries.pick(random, MockDictionaries.POST_ENDINGS)).toString();
    }

    // Случайность

    private static int logNormal(RandomGenerator random, double median, double sigma, int min, int max) {
        long value = Math.round(median * Math.exp(sigma * random.nextGaussian()));
        return (int) Math.max(min, Math.min(max, value));
    }

    private static long randomUserId(RandomGenerator random) {
        return MIN_USER_ID + random.nextLong(USER_ID_RANGE);
    }

    /** Свой генератор на каждую пару (назначение, id). */
    private RandomGenerator random(String purpose, long id) {
        return new SplittableRandom(mix(seed ^ mix(purpose.hashCode()) ^ mix(id + 0x9E3779B97F4A7C15L)));
    }

    /** Финализатор SplitMix64. */
    private static long mix(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
