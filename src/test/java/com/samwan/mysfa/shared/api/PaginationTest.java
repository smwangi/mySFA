package com.samwan.mysfa.shared.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.shared.domain.UuidV7;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class PaginationTest {

    @Test
    void defaultsToFirstPageOfFifty() {
        PageQuery query = PageQuery.of(null, null);
        assertThat(query.limit()).isEqualTo(PageQuery.DEFAULT_LIMIT);
        assertThat(query.after()).isNull();
        assertThat(query.fetchSize()).isEqualTo(51);
    }

    @Test
    void cursorRoundTripsAndIsUrlSafe() {
        UUID id = UuidV7.next();
        String cursor = PageQuery.encode(id);
        assertThat(cursor).hasSize(22).matches("[A-Za-z0-9_-]+");
        assertThat(PageQuery.of(10, cursor).after()).isEqualTo(id);
    }

    @Test
    void rejectsBadLimitsAndCursors() {
        assertThatThrownBy(() -> PageQuery.of(0, null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PageQuery.of(101, null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PageQuery.of(10, "not-a-cursor!")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> PageQuery.of(10, "AAAA")).isInstanceOf(ApiException.class);
    }

    @Test
    void pageHasNextCursorOnlyWhenMoreRowsExist() {
        List<UUID> ids = List.of(UuidV7.at(1), UuidV7.at(2), UuidV7.at(3));
        PageQuery twoPerPage = PageQuery.of(2, null);

        CursorPage<String> first = CursorPage.of(ids, twoPerPage, Function.identity(), UUID::toString);
        assertThat(first.items()).containsExactly(ids.get(0).toString(), ids.get(1).toString());
        assertThat(PageQuery.of(2, first.nextCursor()).after()).isEqualTo(ids.get(1));

        CursorPage<String> last = CursorPage.of(ids.subList(2, 3), twoPerPage, Function.identity(), UUID::toString);
        assertThat(last.items()).hasSize(1);
        assertThat(last.nextCursor()).isNull();
    }
}
