package org.example.service;

import org.example.dto.UserSearchResponse;
import org.example.dto.UserSearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Собирает пользователей города. users.search отдаёт максимум 1000 на набор фильтров,
 * поэтому поиск делится по возрасту и полу, а большие сегменты ещё и по месяцу рождения.
 */
public class UserCollector {

    private static final Logger log = LoggerFactory.getLogger(UserCollector.class);

    private static final int FEMALE = 1;
    private static final int MALE = 2;

    private final VkApi api;
    private final int ageFrom;
    private final int ageTo;

    public UserCollector(VkApi api, int ageFrom, int ageTo) {
        this.api = api;
        this.ageFrom = ageFrom;
        this.ageTo = ageTo;
    }

    /** Может вернуть меньше targetCount, если в городе столько нет. */
    public List<UserSearchResult> collect(long cityId, int targetCount, ProgressListener progress) {
        Map<Long, UserSearchResult> collected = new LinkedHashMap<>();
        UserSearchQuery cityQuery = UserSearchQuery.inCity(cityId);

        // Пол во внутреннем цикле, чтобы при раннем выходе выборка не перекосилась
        for (UserSearchQuery segment : segments(cityQuery)) {
            if (collected.size() >= targetCount) {
                break;
            }
            collectSegment(segment, collected, targetCount);
            progress.onProgress(Math.min(collected.size(), targetCount), targetCount);
        }

        log.info("Собрано {} уникальных пользователей из города {} (цель {})", collected.size(), cityId, targetCount);
        return new ArrayList<>(collected.values());
    }

    private List<UserSearchQuery> segments(UserSearchQuery base) {
        return IntStream.rangeClosed(ageFrom, ageTo)
                .boxed()
                .flatMap(age -> IntStream.of(FEMALE, MALE).mapToObj(sex -> base.withAge(age).withSex(sex)))
                .toList();
    }

    private void collectSegment(UserSearchQuery segment, Map<Long, UserSearchResult> collected, int targetCount) {
        UserSearchResponse page = api.searchUsers(segment, 0, VkApi.USERS_SEARCH_MAX_COUNT);
        addAll(page, collected);
        log.debug("Сегмент {}: всего {}, собрано {}", segment, page.count(), collected.size());

        // VK отдал не всех, делим по месяцу рождения
        boolean truncated = page.count() > VkApi.USERS_SEARCH_MAX_COUNT;
        if (truncated && segment.birthMonth() == null) {
            for (int month = 1; month <= 12 && collected.size() < targetCount; month++) {
                collectSegment(segment.withBirthMonth(month), collected, targetCount);
            }
        } else if (truncated) {
            log.warn("Сегмент {} содержит {} человек, доступны только первые {}",
                    segment, page.count(), VkApi.USERS_SEARCH_MAX_COUNT);
        }
    }

    private static void addAll(UserSearchResponse page, Map<Long, UserSearchResult> collected) {
        if (page.items() != null) {
            page.items().forEach(user -> collected.putIfAbsent(user.id(), user));
        }
    }
}
