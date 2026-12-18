package org.example.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Настройки из config.properties: {@code -Dconfig=путь}, затем рабочая директория, затем classpath.
 * Токен можно задать переменной окружения {@code VK_API_TOKEN}.
 */
public final class AppConfig {

    public static final String DEFAULT_FILE_NAME = "config.properties";
    private static final String TOKEN_ENV_VARIABLE = "VK_API_TOKEN";
    private static final String TOKEN_PLACEHOLDER = "<INSERT TOKEN HERE>";

    private final Properties properties;
    /** Значения из кода, важнее файла и окружения. Нужны демо-режиму. */
    private final Map<String, String> overrides;

    AppConfig(Properties properties) {
        this(properties, Map.of());
    }

    private AppConfig(Properties properties, Map<String, String> overrides) {
        this.properties = properties;
        this.overrides = Map.copyOf(overrides);
    }

    public static AppConfig load() {
        String explicitPath = System.getProperty("config");
        if (explicitPath != null) {
            return fromFile(Path.of(explicitPath));
        }
        Path workingDirFile = Path.of(DEFAULT_FILE_NAME);
        if (Files.isRegularFile(workingDirFile)) {
            return fromFile(workingDirFile);
        }
        return fromClasspath(DEFAULT_FILE_NAME);
    }

    /** Как {@link #load()}, но если файла нет, берёт значения по умолчанию. */
    public static AppConfig loadOrDefaults() {
        boolean hasFile = System.getProperty("config") != null
                || Files.isRegularFile(Path.of(DEFAULT_FILE_NAME))
                || AppConfig.class.getClassLoader().getResource(DEFAULT_FILE_NAME) != null;
        return hasFile ? load() : new AppConfig(new Properties());
    }

    public AppConfig withOverrides(Map<String, String> values) {
        Map<String, String> merged = new HashMap<>(overrides);
        merged.putAll(values);
        return new AppConfig(properties, merged);
    }

    public static AppConfig fromFile(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Properties properties = new Properties();
            properties.load(reader);
            return new AppConfig(properties);
        } catch (IOException e) {
            throw new ConfigException("Не удалось прочитать файл конфигурации " + path.toAbsolutePath(), e);
        }
    }

    static AppConfig fromClasspath(String resourceName) {
        try (InputStream input = AppConfig.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (input == null) {
                throw new ConfigException("Файл " + resourceName + " не найден. Скопируйте config.properties.example "
                        + "в config.properties и укажите токен VK.");
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            return new AppConfig(properties);
        } catch (IOException e) {
            throw new ConfigException("Не удалось прочитать " + resourceName + " из classpath", e);
        }
    }

    public static AppConfig of(Properties properties) {
        return new AppConfig(properties);
    }

    // VK API

    public String token() {
        String fromEnv = System.getenv(TOKEN_ENV_VARIABLE);
        String token;
        if (overrides.containsKey("vk.api.token")) {
            token = overrides.get("vk.api.token");
        } else if (fromEnv != null && !fromEnv.isBlank()) {
            token = fromEnv;
        } else {
            token = properties.getProperty("vk.api.token");
        }
        if (token == null || token.isBlank() || token.trim().equals(TOKEN_PLACEHOLDER)) {
            throw new ConfigException("Не задан access token: заполните vk.api.token в config.properties "
                    + "или переменную окружения " + TOKEN_ENV_VARIABLE);
        }
        return token.trim();
    }

    public String apiVersion() {
        return getString("vk.api.version", "5.199");
    }

    public String baseUrl() {
        String url = getString("vk.api.base-url", "https://api.vk.com/method/");
        return url.endsWith("/") ? url : url + "/";
    }

    /** Пауза между запросами: VK разрешает 3 запроса в секунду. */
    public Duration requestDelay() {
        return Duration.ofMillis(getInt("vk.api.request-delay-ms", 350));
    }

    public int maxRetries() {
        return getInt("vk.api.max-retries", 3);
    }

    public Duration requestTimeout() {
        return Duration.ofSeconds(getInt("vk.api.timeout-seconds", 30));
    }

    // Поиск

    public long searchCityId() {
        return getInt("search.city-id", 119);
    }

    public String searchCityName() {
        return getString("search.city-name", "Ростов-на-Дону");
    }

    public int searchTargetUsers() {
        return getInt("search.target-users", 5000);
    }

    public int searchAgeFrom() {
        return getInt("search.age-from", 14);
    }

    public int searchAgeTo() {
        return getInt("search.age-to", 80);
    }

    /** Сколько открытых профилей проверять при выборе, 0 значит все. */
    public int selectionMaxCandidates() {
        return getInt("selection.max-candidates", 0);
    }

    // Статистика

    public int friendsSampleSize() {
        return getInt("stats.friends-sample-size", 50);
    }

    public int wallPostsCount() {
        return getInt("stats.wall-posts", 100);
    }

    public int topCitiesLimit() {
        return getInt("stats.top-cities", 5);
    }

    public int topGroupsLimit() {
        return getInt("stats.top-groups", 10);
    }

    public int topPostsLimit() {
        return getInt("stats.top-posts", 3);
    }

    // Экспорт

    public Path exportDirectory() {
        return Path.of(getString("export.dir", "exports"));
    }

    public boolean csvExportEnabled() {
        return Boolean.parseBoolean(getString("export.csv", "true"));
    }

    // Демо-режим

    public long mockSeed() {
        return getInt("mock.seed", 42);
    }

    public int mockPopulation() {
        return getInt("mock.population", 80_000);
    }

    /** Отвечать ошибкой 6, если запросов больше 3 в секунду, как VK. */
    public boolean mockEmulateRateLimit() {
        return Boolean.parseBoolean(getString("mock.emulate-rate-limit", "false"));
    }

    public int mockLatencyMs() {
        return getInt("mock.latency-ms", 0);
    }

    public int mockRequestDelayMs() {
        return getInt("mock.request-delay-ms", mockEmulateRateLimit() ? 350 : 0);
    }

    // Хелперы

    private String raw(String key) {
        return overrides.containsKey(key) ? overrides.get(key) : properties.getProperty(key);
    }

    private String getString(String key, String defaultValue) {
        String value = raw(key);
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }

    private int getInt(String key, int defaultValue) {
        String value = raw(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new ConfigException("Параметр " + key + " должен быть целым числом, получено: " + value, e);
        }
    }
}
