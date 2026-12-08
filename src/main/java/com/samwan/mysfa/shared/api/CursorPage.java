package com.samwan.mysfa.shared.api;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * One page of a list response: {@code {"items": [...], "nextCursor": "..."}}. {@code nextCursor}
 * is null on the last page; pass it back as {@code ?cursor=} to get the next one.
 */
public record CursorPage<T>(List<T> items, String nextCursor) {

    /**
     * Builds a page from rows fetched with {@link PageQuery#fetchSize()} (ordered by id).
     *
     * @param rows   up to {@code limit + 1} rows
     * @param idOf   the row's id, for the cursor
     * @param toItem maps a row to its API representation
     */
    public static <R, T> CursorPage<T> of(List<R> rows, PageQuery query, Function<R, UUID> idOf, Function<R, T> toItem) {
        boolean hasMore = rows.size() > query.limit();
        List<R> page = hasMore ? rows.subList(0, query.limit()) : rows;
        String next = hasMore ? PageQuery.encode(idOf.apply(page.get(page.size() - 1))) : null;
        return new CursorPage<>(page.stream().map(toItem).toList(), next);
    }
}
