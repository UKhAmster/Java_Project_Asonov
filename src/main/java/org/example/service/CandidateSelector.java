package org.example.service;

import org.example.dto.UserSearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Выбирает открытый профиль с максимумом друзей. users.search не возвращает число друзей,
 * поэтому для каждого открытого профиля вызывается friends.get с count=1.
 */
public class CandidateSelector {

    private static final Logger log = LoggerFactory.getLogger(CandidateSelector.class);

    private final VkApi api;

    public CandidateSelector(VkApi api) {
        this.api = api;
    }

    public record Selection(UserSearchResult user, int friendsCount, int openProfiles, int checkedProfiles) {
    }

    /** maxCandidates: сколько открытых профилей проверить, 0 значит все. */
    public Optional<Selection> selectMostFriended(List<UserSearchResult> users, int maxCandidates,
                                                  ProgressListener progress) {
        List<UserSearchResult> openProfiles = users.stream()
                .filter(UserSearchResult::isOpenProfile)
                .toList();
        List<UserSearchResult> candidates = openProfiles.stream()
                .limit(maxCandidates > 0 ? maxCandidates : Long.MAX_VALUE)
                .toList();
        log.info("Открытых профилей: {} из {}, проверяем {}", openProfiles.size(), users.size(), candidates.size());

        AtomicInteger processed = new AtomicInteger();
        List<CandidateWithCount> checked = candidates.stream()
                .flatMap(user -> {
                    OptionalInt count = api.findFriendsCount(user.id());
                    progress.onProgress(processed.incrementAndGet(), candidates.size());
                    // Пусто, если профиль закрыли после поиска
                    return count.stream().mapToObj(friends -> new CandidateWithCount(user, friends));
                })
                .toList();

        Optional<CandidateWithCount> best = checked.stream()
                .max(Comparator.comparingInt(CandidateWithCount::friendsCount));

        return best.map(candidate -> {
            log.info("Выбран пользователь {} (id {}) с {} друзьями",
                    candidate.user().fullName(), candidate.user().id(), candidate.friendsCount());
            return new Selection(candidate.user(), candidate.friendsCount(), openProfiles.size(), checked.size());
        });
    }

    private record CandidateWithCount(UserSearchResult user, int friendsCount) {
    }
}
