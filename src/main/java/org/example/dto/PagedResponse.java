package org.example.dto;

import java.util.List;

/** count: сколько элементов всего, а не на странице. */
public interface PagedResponse<T> {

    int count();

    List<T> items();
}
