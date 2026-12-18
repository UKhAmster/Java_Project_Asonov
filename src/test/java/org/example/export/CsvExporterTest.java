package org.example.export;

import org.example.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvExporterTest {

    private static final LocalDateTime TIME = LocalDateTime.of(2025, 10, 13, 14, 23, 45);

    @TempDir
    Path dir;

    @Test
    void exportsFriendsWithKnownCounts() throws IOException {
        Path file = new CsvExporter(dir).exportFriends(42, TIME,
                List.of(TestData.friend(123, "Москва", false), TestData.friend(456, null, true)),
                Map.of(123L, 456));

        assertEquals("friends_42_20251013_142345.csv", file.getFileName().toString());
        assertEquals(List.of(
                "ID,FirstName,LastName,City,FriendsCount",
                "123,Имя123,Фамилия123,Москва,456",
                "456,Имя456,Фамилия456,,"), Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    @Test
    void exportsGroupsEscapingSpecialCharacters() throws IOException {
        Path file = new CsvExporter(dir).exportGroups(42, TIME,
                List.of(TestData.group(1, "Клуб, \"любителей\" Java", 15432)));

        assertEquals(List.of(
                "ID,Name,City,MembersCount",
                "1,\"Клуб, \"\"любителей\"\" Java\",,15432"), Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    @Test
    void escapesLineBreaks() {
        assertEquals("\"a\nb\"", CsvExporter.escape("a\nb"));
        assertEquals("plain", CsvExporter.escape("plain"));
    }
}
