package org.example.export;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import org.example.stats.model.UserStatisticsReport;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** statistics_[userId]_[timestamp].json, поля в snake_case. */
public class JsonExporter {

    private final Path directory;
    private final Gson gson;

    public JsonExporter(Path directory) {
        this.directory = directory;
        this.gson = new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
                // Gson не умеет java.time
                .registerTypeAdapter(LocalDateTime.class, (JsonSerializer<LocalDateTime>) (value, type, context) ->
                        new JsonPrimitive(value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)))
                .create();
    }

    public Path export(UserStatisticsReport report) throws IOException {
        String fileName = ExportFiles.fileName("statistics", report.user().id(), report.generatedAt(), "json");
        Path file = ExportFiles.prepare(directory, fileName);
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            gson.toJson(report, writer);
        }
        return file;
    }

    String toJson(UserStatisticsReport report) {
        return gson.toJson(report);
    }
}
