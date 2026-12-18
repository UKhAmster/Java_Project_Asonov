package org.example.stats.model;

/** Сколько пользователей нашли и проверили и сколько друзей у выбранного. */
public record SearchSummary(
        long cityId,
        String cityName,
        int collectedUsers,
        int openProfiles,
        int checkedProfiles,
        int friendsCount) {
}
