package org.example.export;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

final class ExportFiles {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private ExportFiles() {
    }

    /** statistics_12345_20251013_142345.json */
    static String fileName(String prefix, long userId, LocalDateTime timestamp, String extension) {
        return prefix + "_" + userId + "_" + timestamp.format(TIMESTAMP) + "." + extension;
    }

    static Path prepare(Path directory, String fileName) throws IOException {
        Files.createDirectories(directory);
        return directory.resolve(fileName);
    }
}
