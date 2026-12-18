package org.example.service;

import org.example.dto.PagedResponse;

import java.util.ArrayList;
import java.util.List;

/** Постраничная загрузка через offset/count. */
final class Pagination {

    private Pagination() {
    }

    @FunctionalInterface
    interface PageFetcher<T> {
        PagedResponse<T> fetch(int offset, int count);
    }

    /** Загружает до {@code limit} элементов страницами по {@code pageSize}. */
    static <T> PagedResult<T> fetchAll(PageFetcher<T> fetcher, int pageSize, int limit) {
        List<T> items = new ArrayList<>();
        int totalCount = 0;
        int offset = 0;

        while (items.size() < limit) {
            int count = Math.min(pageSize, limit - items.size());
            PagedResponse<T> page = fetcher.fetch(offset, count);
            totalCount = page.count();
            List<T> pageItems = page.items() == null ? List.of() : page.items();
            items.addAll(pageItems);
            offset += count;

            if (pageItems.isEmpty() || offset >= totalCount) {
                break;
            }
        }
        return new PagedResult<>(totalCount, List.copyOf(items));
    }
}
