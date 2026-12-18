package org.example.mock;

import org.example.mock.VkWorld.Profile;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VkWorldTest {

    private static final VkWorld WORLD = new VkWorld(42, 20_000, 119, "Ростов-на-Дону");

    @Test
    void sameSeedGivesSameWorld() {
        VkWorld other = new VkWorld(42, 20_000, 119, "Ростов-на-Дону");

        assertEquals(WORLD.residents().subList(0, 100), other.residents().subList(0, 100));
        Profile someone = WORLD.residents().get(7);
        assertEquals(WORLD.friendIds(someone), other.friendIds(other.profile(someone.id())));
        assertEquals(WORLD.wallPost(someone, 3), other.wallPost(someone, 3));
    }

    @Test
    void differentSeedGivesDifferentWorld() {
        VkWorld other = new VkWorld(7, 20_000, 119, "Ростов-на-Дону");

        assertNotEquals(WORLD.residents().getFirst(), other.residents().getFirst());
    }

    @Test
    void friendListMatchesFriendsCountAndHasNoDuplicatesOrSelf() {
        WORLD.residents().stream().limit(200).forEach(profile -> {
            List<Long> friends = WORLD.friendIds(profile);
            assertEquals(profile.friendsCount(), friends.size());
            assertEquals(friends.size(), new HashSet<>(friends).size());
            assertFalse(friends.contains(profile.id()));
        });
    }

    @Test
    void residentIdsAreUniqueAndLiveInHomeCity() {
        Set<Long> ids = new HashSet<>();
        WORLD.residents().forEach(profile -> {
            assertTrue(ids.add(profile.id()));
            assertEquals(119, profile.city().id());
        });
    }

    @Test
    void distributionsLookLikeVk() {
        List<Profile> residents = WORLD.residents();
        double closedShare = residents.stream().filter(Profile::closed).count() / (double) residents.size();
        double medianFriends = residents.stream().mapToInt(Profile::friendsCount).sorted()
                .skip(residents.size() / 2).findFirst().orElseThrow();
        int maxFriends = residents.stream().mapToInt(Profile::friendsCount).max().orElseThrow();

        assertTrue(closedShare > 0.25 && closedShare < 0.4, "доля закрытых: " + closedShare);
        assertTrue(medianFriends > 60 && medianFriends < 200, "медиана друзей: " + medianFriends);
        assertTrue(maxFriends > 3_000 && maxFriends <= VkWorld.MAX_FRIENDS, "максимум друзей: " + maxFriends);
    }

    @Test
    void someAgeSegmentsExceedSearchLimit() {
        // Нужно, чтобы демо проверяло дробление по месяцу
        long biggestSegment = WORLD.residents().stream()
                .filter(profile -> profile.age() == 30 && profile.sex() == 1)
                .count();
        VkWorld big = new VkWorld(42, 80_000, 119, "Ростов-на-Дону");
        long biggestInDefaultWorld = big.residents().stream()
                .filter(profile -> profile.age() == 30 && profile.sex() == 1)
                .count();

        assertTrue(biggestSegment > 0);
        assertTrue(biggestInDefaultWorld > 1000, "сегмент 30 лет / женщины: " + biggestInDefaultWorld);
    }
}
