package org.example.service;

import java.util.List;

/** totalCount берётся из поля count. При лимите items короче. */
public record PagedResult<T>(int totalCount, List<T> items) {
}
