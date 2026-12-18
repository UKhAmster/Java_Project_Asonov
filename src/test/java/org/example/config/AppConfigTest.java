package org.example.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppConfigTest {

    @TempDir
    Path dir;

    @Test
    void readsUtf8FileWithDefaults() throws IOException {
        Path file = dir.resolve("config.properties");
        Files.writeString(file, """
                vk.api.token=abc
                vk.api.version=5.131
                search.city-name=Ростов-на-Дону
                """, StandardCharsets.UTF_8);

        AppConfig config = AppConfig.fromFile(file);

        assertEquals("5.131", config.apiVersion());
        assertEquals("Ростов-на-Дону", config.searchCityName());
        assertEquals(Duration.ofMillis(350), config.requestDelay());
        assertEquals("https://api.vk.com/method/", config.baseUrl());
        assertEquals(5000, config.searchTargetUsers());
    }

    @Test
    void rejectsPlaceholderToken() {
        Properties properties = new Properties();
        properties.setProperty("vk.api.token", "<INSERT TOKEN HERE>");

        // Переменная окружения важнее файла
        if (System.getenv("VK_API_TOKEN") == null) {
            assertThrows(ConfigException.class, () -> AppConfig.of(properties).token());
        }
    }

    @Test
    void rejectsNonNumericValues() {
        Properties properties = new Properties();
        properties.setProperty("search.target-users", "много");

        assertThrows(ConfigException.class, () -> AppConfig.of(properties).searchTargetUsers());
    }
}
