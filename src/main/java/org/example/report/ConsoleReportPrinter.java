package org.example.report;

import org.example.stats.model.CityShare;
import org.example.stats.model.FriendStats;
import org.example.stats.model.GroupStats;
import org.example.stats.model.GroupSummary;
import org.example.stats.model.PostStats;
import org.example.stats.model.PostSummary;
import org.example.stats.model.SampleAverage;
import org.example.stats.model.SearchSummary;
import org.example.stats.model.UserStatisticsReport;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public class ConsoleReportPrinter {

    private final PrintStream out;

    public ConsoleReportPrinter(PrintStream out) {
        this.out = out;
    }

    public void print(UserStatisticsReport report) {
        out.printf("%n=== СТАТИСТИКА ПОЛЬЗОВАТЕЛЯ: %s (id: %d) ===%n",
                report.user().fullName(), report.user().id());
        out.println(report.user().profileUrl());
        if (report.isSynthetic()) {
            out.println("ВНИМАНИЕ: данные синтетические (" + report.dataSource() + "), это не реальный VK");
        }
        printSearch(report.search());
        printFriends(report.statistics().friends());
        printGroups(report.statistics().groups());
        printPosts(report.statistics().posts());
        out.println();
    }

    private void printSearch(SearchSummary search) {
        if (search == null) {
            return;
        }
        out.printf("Выбран среди %s пользователей г. %s: открытых профилей %s, проверено %s%n",
                number(search.collectedUsers()), search.cityName(),
                number(search.openProfiles()), number(search.checkedProfiles()));
    }

    private void printFriends(FriendStats stats) {
        out.println();
        out.println("[ДРУЗЬЯ]");
        if (!stats.available()) {
            out.println(stats.unavailableReason());
            return;
        }
        out.printf("Всего друзей: %s%n", number(stats.total()));
        out.printf("Топ-%d городов:%n", stats.topCities().size());
        printNumbered(stats.topCities(), (CityShare city) -> String.format(Locale.US, "%s: %s (%.1f%%)",
                city.city(), friends(city.friends()), city.percent()));
        out.printf(Locale.US, "Закрытых профилей: %.1f%% (%s из %s)%n",
                stats.closedPercent(), number(stats.closedProfiles()), number(stats.loaded()));
        if (stats.deactivated() > 0) {
            out.printf("Удалённых или заблокированных страниц: %s%n", number(stats.deactivated()));
        }
        SampleAverage sample = stats.firstFriendsAverage();
        out.printf(Locale.US, "Среднее количество друзей у первых %d друзей: %.1f (по %d открытым профилям)%n",
                sample.sampleSize(), sample.average(), sample.counted());
    }

    private void printGroups(GroupStats stats) {
        out.println();
        out.println("[ГРУППЫ]");
        if (!stats.available()) {
            out.println(stats.unavailableReason());
            return;
        }
        out.printf("Всего групп: %s%n", number(stats.total()));
        if (stats.withMembers() == 0) {
            return;
        }
        out.printf("Топ-%d групп по количеству подписчиков:%n", stats.topByMembers().size());
        printNumbered(stats.topByMembers(), this::groupLine);
        out.printf("Средний размер группы: %s%n", members(Math.round(stats.averageMembers())));
        out.printf("Самая маленькая группа: %s%n", groupLine(stats.smallest()));
        out.printf("Самая большая группа: %s%n", groupLine(stats.largest()));
    }

    private void printPosts(PostStats stats) {
        out.println();
        out.println("[ПОСТЫ]");
        if (!stats.available()) {
            out.println(stats.unavailableReason());
            return;
        }
        out.printf("Всего постов: %s (всего на стене: %s)%n", number(stats.analyzed()), number(stats.totalOnWall()));
        if (stats.analyzed() == 0) {
            return;
        }
        out.printf(Locale.US, "Средняя активность: %.1f реакций на пост%n", stats.averageActivity());
        out.printf("Топ-%d поста:%n", stats.topPosts().size());
        printNumbered(stats.topPosts(), this::postLine);
        out.printf(Locale.US, "Средняя длина текста: %.1f символов%n", stats.averageTextLength());
        out.println("Распределение по типам:");
        stats.typeDistribution().forEach((type, count) -> out.printf("  %-9s %d%n", type + ":", count));
    }

    private String groupLine(GroupSummary group) {
        return String.format("%s — %s", group.name(), members(group.membersCount()));
    }

    private String postLine(PostSummary post) {
        String title = post.textPreview().isEmpty() ? "[без текста]" : "\"" + post.textPreview() + "\"";
        return String.format("%s (%s, %s, %s)", title,
                countWithNoun(post.likes(), "лайк", "лайка", "лайков"),
                countWithNoun(post.reposts(), "репост", "репоста", "репостов"),
                countWithNoun(post.comments(), "комментарий", "комментария", "комментариев"));
    }

    private <T> void printNumbered(List<T> items, Function<T, String> formatter) {
        for (int i = 0; i < items.size(); i++) {
            out.printf("  %d. %s%n", i + 1, formatter.apply(items.get(i)));
        }
    }

    private static String friends(long count) {
        return countWithNoun(count, "друг", "друга", "друзей");
    }

    private static String members(long count) {
        return countWithNoun(count, "участник", "участника", "участников");
    }

    private static String countWithNoun(long count, String one, String few, String many) {
        return number(count) + " " + RussianPlural.choose(count, one, few, many);
    }

    /** 15432 → 15,432 */
    private static String number(long value) {
        return String.format(Locale.US, "%,d", value);
    }
}
