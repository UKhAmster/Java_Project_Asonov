package org.example.report;

import org.example.stats.model.CityShare;
import org.example.stats.model.FriendStats;
import org.example.stats.model.GroupStats;
import org.example.stats.model.GroupSummary;
import org.example.stats.model.PostStats;
import org.example.stats.model.PostSummary;
import org.example.stats.model.ReportUser;
import org.example.stats.model.SampleAverage;
import org.example.stats.model.Statistics;
import org.example.stats.model.UserStatisticsReport;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleReportPrinterTest {

    @Test
    void printsReportInAssignmentFormat() {
        GroupSummary big = new GroupSummary(1, "Большая", "big", 15432);
        var report = new UserStatisticsReport(
                ReportUser.of(12345, "Иван", "Иванов"), "mock (seed=42)", null,
                new Statistics(
                        new FriendStats(true, null, 523, 523, 64, 12.24, 0,
                                List.of(new CityShare("Москва", 145, 27.72)), new SampleAverage(50, 41, 234.5)),
                        new GroupStats(true, null, 78, 1, List.of(big), 15432, big, big),
                        new PostStats(true, null, 100, 250, 45.3,
                                List.of(new PostSummary(1, "Заголовок поста", 342, 56, 1, 399)), 12.0,
                                Map.of("post", 100L))),
                LocalDateTime.now());

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        new ConsoleReportPrinter(new PrintStream(buffer, true, StandardCharsets.UTF_8)).print(report);
        String output = buffer.toString(StandardCharsets.UTF_8);

        assertTrue(output.contains("=== СТАТИСТИКА ПОЛЬЗОВАТЕЛЯ: Иван Иванов (id: 12345) ==="), output);
        assertTrue(output.contains("ВНИМАНИЕ: данные синтетические (mock (seed=42))"), output);
        assertTrue(output.contains("Всего друзей: 523"), output);
        assertTrue(output.contains("1. Москва: 145 друзей (27.7%)"), output);
        assertTrue(output.contains("Средний размер группы: 15,432 участника"), output);
        assertTrue(output.contains("Средняя активность: 45.3 реакций на пост"), output);
        assertTrue(output.contains("1. \"Заголовок поста\" (342 лайка, 56 репостов, 1 комментарий)"), output);
    }
}
