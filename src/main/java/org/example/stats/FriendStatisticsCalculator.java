package org.example.stats;

import org.example.dto.City;
import org.example.dto.Friend;
import org.example.stats.model.CityShare;
import org.example.stats.model.FriendStats;
import org.example.stats.model.SampleAverage;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Статистика по друзьям (п. 3.1). */
public class FriendStatisticsCalculator {

    private final int topCitiesLimit;

    public FriendStatisticsCalculator(int topCitiesLimit) {
        this.topCitiesLimit = topCitiesLimit;
    }

    /** sampleFriendCounts: число друзей у доступных профилей из первых sampleSize. */
    public FriendStats calculate(int totalCount, List<Friend> friends, int sampleSize,
                                 List<Integer> sampleFriendCounts) {
        long closed = friends.stream().filter(Friend::isClosed).count();
        long deactivated = friends.stream().filter(Friend::isDeactivated).count();

        return new FriendStats(
                true,
                null,
                totalCount,
                friends.size(),
                closed,
                MathUtils.percent(closed, friends.size()),
                deactivated,
                topCities(friends),
                sampleAverage(sampleSize, sampleFriendCounts));
    }

    /** При равенстве города идут по алфавиту. */
    List<CityShare> topCities(List<Friend> friends) {
        Map<String, Long> friendsByCity = friends.stream()
                .map(Friend::city)
                .filter(Objects::nonNull)
                .map(City::title)
                .filter(title -> title != null && !title.isBlank())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return friendsByCity.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(topCitiesLimit)
                .map(entry -> new CityShare(entry.getKey(), entry.getValue(),
                        MathUtils.percent(entry.getValue(), friends.size())))
                .toList();
    }

    static SampleAverage sampleAverage(int sampleSize, List<Integer> friendCounts) {
        double average = friendCounts.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0);
        return new SampleAverage(sampleSize, friendCounts.size(), MathUtils.round(average));
    }
}
