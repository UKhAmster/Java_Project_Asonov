package org.example;

import org.example.client.VkApiClient;
import org.example.client.VkApiException;
import org.example.client.VkClientException;
import org.example.config.AppConfig;
import org.example.config.ConfigException;
import org.example.dto.User;
import org.example.dto.UserSearchResult;
import org.example.export.CsvExporter;
import org.example.export.JsonExporter;
import org.example.mock.MockVkServer;
import org.example.report.ConsoleReportPrinter;
import org.example.service.CandidateSelector;
import org.example.service.ProgressListener;
import org.example.service.StatisticsService;
import org.example.service.UserCollector;
import org.example.service.VkApi;
import org.example.service.VkApiService;
import org.example.stats.FriendStatisticsCalculator;
import org.example.stats.GroupStatisticsCalculator;
import org.example.stats.PostStatisticsCalculator;
import org.example.stats.model.ReportUser;
import org.example.stats.model.SearchSummary;
import org.example.stats.model.UserStatisticsReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * <pre>
 * java -jar vk-api-client.jar              поиск по городу и статистика
 * java -jar vk-api-client.jar 12345        статистика для заданного id
 * java -jar vk-api-client.jar --mock [id]  то же на синтетических данных
 * </pre>
 */
public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private static final int EXIT_ERROR = 1;
    private static final int EXIT_CONFIG_ERROR = 2;
    private static final String MOCK_FLAG = "--mock";

    private Main() {
    }

    public static void main(String[] args) {
        try {
            run(args);
        } catch (ConfigException e) {
            System.err.println("Ошибка конфигурации: " + e.getMessage());
            System.exit(EXIT_CONFIG_ERROR);
        } catch (VkApiException e) {
            // Клиент уже залогировал детали
            log.error("Работа прервана: {}", e.getMessage());
            System.err.println(e.getMessage());
            if (e.errorCode() == VkApiException.AUTHORIZATION_FAILED) {
                System.err.println("Проверьте vk.api.token: токен неверный или просрочен.");
            }
            System.exit(EXIT_ERROR);
        } catch (VkClientException | IOException e) {
            log.error("Работа прервана ошибкой", e);
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(EXIT_ERROR);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println("Использование: java -jar vk-api-client.jar [--mock] [userId]");
            System.exit(EXIT_CONFIG_ERROR);
        }
    }

    private static void run(String[] args) throws IOException {
        List<String> arguments = List.of(args);
        boolean mock = arguments.contains(MOCK_FLAG);
        Optional<Long> userId = arguments.stream()
                .filter(argument -> !argument.equals(MOCK_FLAG))
                .findFirst()
                .map(Main::parseUserId);

        if (!mock) {
            analyze(AppConfig.load(), userId, UserStatisticsReport.SOURCE_VK);
            return;
        }

        // Демо-режим: клиент ходит в локальную заглушку VK, остальной код тот же
        AppConfig fileConfig = AppConfig.loadOrDefaults();
        try (MockVkServer server = MockVkServer.start(0, fileConfig)) {
            AppConfig mockConfig = fileConfig.withOverrides(Map.of(
                    "vk.api.base-url", server.baseUrl(),
                    "vk.api.token", "mock-token",
                    "vk.api.request-delay-ms", String.valueOf(fileConfig.mockRequestDelayMs())));
            System.out.println("ДЕМО-РЕЖИМ: данные синтетические, генерирует локальная заглушка " + server.baseUrl());
            analyze(mockConfig, userId, "mock (seed=" + fileConfig.mockSeed() + ")");
        }
    }

    private static void analyze(AppConfig config, Optional<Long> userId, String dataSource) throws IOException {
        VkApi api = new VkApiService(new VkApiClient(config));

        StatisticsService statisticsService = new StatisticsService(
                api,
                new FriendStatisticsCalculator(config.topCitiesLimit()),
                new GroupStatisticsCalculator(config.topGroupsLimit()),
                new PostStatisticsCalculator(config.topPostsLimit()),
                config.friendsSampleSize(),
                config.wallPostsCount(),
                dataSource,
                Clock.systemDefaultZone());

        Optional<StatisticsService.Analysis> analysis = userId.isPresent()
                ? Optional.of(analyzeGivenUser(api, statisticsService, userId.get()))
                : analyzeMostFriendedInCity(api, statisticsService, config);

        if (analysis.isPresent()) {
            new ConsoleReportPrinter(System.out).print(analysis.get().report());
            export(analysis.get(), config);
        }
    }

    /** Находит в городе человека с максимумом друзей и считает по нему статистику. */
    private static Optional<StatisticsService.Analysis> analyzeMostFriendedInCity(
            VkApi api, StatisticsService statisticsService, AppConfig config) {
        System.out.printf("Поиск пользователей: %s (city_id=%d), цель %d...%n",
                config.searchCityName(), config.searchCityId(), config.searchTargetUsers());
        UserCollector collector = new UserCollector(api, config.searchAgeFrom(), config.searchAgeTo());
        List<UserSearchResult> users = collector.collect(config.searchCityId(), config.searchTargetUsers(),
                consoleProgress("Собрано пользователей"));
        System.out.printf("%nНайдено уникальных пользователей: %d%n", users.size());

        if (users.size() < config.searchTargetUsers()) {
            System.out.printf("Внимание: найдено меньше %d пользователей.%n", config.searchTargetUsers());
        }

        System.out.printf("Подсчёт друзей у открытых профилей (friends.get на каждый, пауза %d мс)...%n",
                config.requestDelay().toMillis());
        CandidateSelector selector = new CandidateSelector(api);
        Optional<CandidateSelector.Selection> found = selector.selectMostFriended(users,
                config.selectionMaxCandidates(), consoleProgress("Проверено профилей"));
        System.out.println();

        if (found.isEmpty()) {
            System.out.println("Не найдено ни одного открытого профиля — статистику считать не для кого.");
            return Optional.empty();
        }

        CandidateSelector.Selection selection = found.get();
        UserSearchResult user = selection.user();
        SearchSummary search = new SearchSummary(config.searchCityId(), config.searchCityName(), users.size(),
                selection.openProfiles(), selection.checkedProfiles(), selection.friendsCount());
        System.out.printf("Выбран: %s (id: %d), друзей: %d. Сбор статистики...%n",
                user.fullName(), user.id(), selection.friendsCount());

        return Optional.of(statisticsService.analyze(
                ReportUser.of(user.id(), user.firstName(), user.lastName()), search));
    }

    private static StatisticsService.Analysis analyzeGivenUser(VkApi api, StatisticsService statisticsService,
                                                               long userId) {
        User user = api.getUser(userId);
        System.out.printf("Сбор статистики для %s (id: %d)...%n", user.fullName(), user.id());
        return statisticsService.analyze(ReportUser.of(user.id(), user.firstName(), user.lastName()), null);
    }

    private static void export(StatisticsService.Analysis analysis, AppConfig config) throws IOException {
        UserStatisticsReport report = analysis.report();
        Path json = new JsonExporter(config.exportDirectory()).export(report);
        System.out.println("JSON: " + json.toAbsolutePath());

        if (config.csvExportEnabled()) {
            CsvExporter csv = new CsvExporter(config.exportDirectory());
            long userId = report.user().id();
            System.out.println("CSV:  " + csv.exportFriends(userId, report.generatedAt(),
                    analysis.friends(), analysis.knownFriendCounts()).toAbsolutePath());
            System.out.println("CSV:  " + csv.exportGroups(userId, report.generatedAt(),
                    analysis.groups()).toAbsolutePath());
        }
    }

    private static long parseUserId(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Некорректный id пользователя: " + value, e);
        }
    }

    private static ProgressListener consoleProgress(String label) {
        return (done, total) -> System.out.printf("\r%s: %d/%d", label, done, total);
    }
}
