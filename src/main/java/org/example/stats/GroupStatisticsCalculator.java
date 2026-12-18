package org.example.stats;

import org.example.dto.Group;
import org.example.stats.model.GroupStats;
import org.example.stats.model.GroupSummary;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Статистика по сообществам (п. 3.2). */
public class GroupStatisticsCalculator {

    private static final Comparator<Group> BY_MEMBERS = Comparator.comparingInt(Group::membersCount);

    private final int topGroupsLimit;

    public GroupStatisticsCalculator(int topGroupsLimit) {
        this.topGroupsLimit = topGroupsLimit;
    }

    public GroupStats calculate(int totalCount, List<Group> groups) {
        // У заблокированных нет members_count
        List<Group> withMembers = groups.stream()
                .filter(group -> group.membersCount() != null)
                .toList();

        List<GroupSummary> top = withMembers.stream()
                .sorted(BY_MEMBERS.reversed())
                .limit(topGroupsLimit)
                .map(GroupStatisticsCalculator::toSummary)
                .toList();

        double average = withMembers.stream()
                .mapToInt(Group::membersCount)
                .average()
                .orElse(0);

        return new GroupStats(
                true,
                null,
                totalCount,
                withMembers.size(),
                top,
                MathUtils.round(average),
                withMembers.stream().min(BY_MEMBERS).map(GroupStatisticsCalculator::toSummary).orElse(null),
                withMembers.stream().max(BY_MEMBERS).map(GroupStatisticsCalculator::toSummary).orElse(null));
    }

    private static GroupSummary toSummary(Group group) {
        return new GroupSummary(group.id(), Objects.requireNonNullElse(group.name(), ""),
                group.screenName(), group.membersCount());
    }
}
