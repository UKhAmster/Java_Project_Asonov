package org.example.stats.model;

import java.time.LocalDateTime;

/** dataSource: {@value #SOURCE_VK} или описание заглушки. search равен null, если id задан вручную. */
public record UserStatisticsReport(
        ReportUser user,
        String dataSource,
        SearchSummary search,
        Statistics statistics,
        LocalDateTime generatedAt) {

    public static final String SOURCE_VK = "vk";

    public boolean isSynthetic() {
        return !SOURCE_VK.equals(dataSource);
    }
}
