package org.example.export;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.example.stats.model.CityShare;
import org.example.stats.model.FriendStats;
import org.example.stats.model.GroupStats;
import org.example.stats.model.PostStats;
import org.example.stats.model.ReportUser;
import org.example.stats.model.SampleAverage;
import org.example.stats.model.Statistics;
import org.example.stats.model.UserStatisticsReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class JsonExporterTest {

    @TempDir
    Path dir;

    private final UserStatisticsReport report = new UserStatisticsReport(
            ReportUser.of(12345, "Иван", "Иванов"),
            UserStatisticsReport.SOURCE_VK,
            null,
            new Statistics(
                    new FriendStats(true, null, 523, 523, 10, 1.91, 0,
                            List.of(new CityShare("Москва", 145, 27.72)), new SampleAverage(50, 40, 312.5)),
                    GroupStats.unavailable("Нет доступа"),
                    PostStats.unavailable("Нет доступа")),
            LocalDateTime.of(2025, 10, 13, 14, 23, 45));

    @Test
    void writesSnakeCaseStructureFromAssignment() throws IOException {
        Path file = new JsonExporter(dir).export(report);

        assertEquals("statistics_12345_20251013_142345.json", file.getFileName().toString());
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();

        assertEquals("Иван", root.getAsJsonObject("user").get("first_name").getAsString());
        assertEquals("2025-10-13T14:23:45", root.get("generated_at").getAsString());
        assertEquals("vk", root.get("data_source").getAsString());
        JsonObject friends = root.getAsJsonObject("statistics").getAsJsonObject("friends");
        assertEquals(523, friends.get("total").getAsInt());
        assertEquals("Москва", friends.getAsJsonArray("top_cities").get(0).getAsJsonObject().get("city").getAsString());
        assertEquals(312.5, friends.getAsJsonObject("first_friends_average").get("average").getAsDouble());
        assertFalse(root.getAsJsonObject("statistics").getAsJsonObject("groups").get("available").getAsBoolean());
    }
}
