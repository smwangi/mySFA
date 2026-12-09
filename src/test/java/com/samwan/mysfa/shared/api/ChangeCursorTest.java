package com.samwan.mysfa.shared.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.samwan.mysfa.shared.domain.UuidV7;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ChangeCursorTest {

    @Test
    void roundTripsAtMicrosecondPrecision() {
        ChangeCursor cursor = new ChangeCursor(Instant.parse("2026-12-10T09:00:00.123456789Z"), UuidV7.next());
        ChangeCursor decoded = ChangeCursor.decode(cursor.encode());
        assertThat(decoded).isEqualTo(cursor);
        assertThat(decoded.changedAt()).isEqualTo(Instant.parse("2026-12-10T09:00:00.123456Z"));
    }

    @Test
    void rejectsForeignCursors() {
        assertThatThrownBy(() -> ChangeCursor.decode("not-a-cursor")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ChangeCursor.decode(PageQuery.encode(UuidV7.next()))).isInstanceOf(ApiException.class);
    }
}
