package org.example.export;

import org.example.dto.City;
import org.example.dto.Friend;
import org.example.dto.Group;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** CSV по RFC 4180. FriendsCount известен только для первых N друзей. */
public class CsvExporter {

    private static final String FRIENDS_HEADER = "ID,FirstName,LastName,City,FriendsCount";
    private static final String GROUPS_HEADER = "ID,Name,City,MembersCount";

    private final Path directory;

    public CsvExporter(Path directory) {
        this.directory = directory;
    }

    public Path exportFriends(long userId, LocalDateTime timestamp, List<Friend> friends,
                              Map<Long, Integer> knownFriendCounts) throws IOException {
        return write("friends", userId, timestamp, FRIENDS_HEADER, friends, friend -> row(
                friend.id(),
                friend.firstName(),
                friend.lastName(),
                cityTitle(friend.city()),
                knownFriendCounts.get(friend.id())));
    }

    public Path exportGroups(long userId, LocalDateTime timestamp, List<Group> groups) throws IOException {
        return write("groups", userId, timestamp, GROUPS_HEADER, groups, group -> row(
                group.id(),
                group.name(),
                cityTitle(group.city()),
                group.membersCount()));
    }

    private <T> Path write(String prefix, long userId, LocalDateTime timestamp, String header,
                           List<T> items, Function<T, String> toRow) throws IOException {
        Path file = ExportFiles.prepare(directory, ExportFiles.fileName(prefix, userId, timestamp, "csv"));
        List<String> lines = Stream.concat(Stream.of(header), items.stream().map(toRow)).toList();
        Files.write(file, lines, StandardCharsets.UTF_8);
        return file;
    }

    private static String cityTitle(City city) {
        return city == null ? null : city.title();
    }

    /** Для null ячейка пустая. */
    static String row(Object... values) {
        return Stream.of(values)
                .map(value -> escape(Objects.toString(value, "")))
                .collect(Collectors.joining(","));
    }

    static String escape(String value) {
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        return needsQuotes ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }
}
