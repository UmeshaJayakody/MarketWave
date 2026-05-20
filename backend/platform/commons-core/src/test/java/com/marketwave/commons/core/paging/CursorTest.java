package com.marketwave.commons.core.paging;

import com.marketwave.commons.core.error.BadRequestException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CursorTest {

    @Test
    void roundTripsThroughOpaqueToken() {
        Cursor cursor = new Cursor("2026-05-19T10:00:00Z", UUID.randomUUID());

        assertThat(Cursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @Test
    void sortValueMayContainSeparator() {
        Cursor cursor = new Cursor("a|b", UUID.randomUUID());

        assertThat(Cursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> Cursor.decode("not-a-cursor"))
                .isInstanceOf(BadRequestException.class);
    }

    @Nested
    class PageAssembly {

        record Row(int value, UUID id) {
        }

        private final List<Row> rows = List.of(
                new Row(3, UUID.randomUUID()), new Row(2, UUID.randomUUID()), new Row(1, UUID.randomUUID()));

        @Test
        void extraRowMeansAnotherPage() {
            CursorPage<Row> page = CursorPage.of(rows, 2, r -> new Cursor(String.valueOf(r.value()), r.id()));

            assertThat(page.items()).hasSize(2);
            assertThat(page.hasMore()).isTrue();
            assertThat(Cursor.decode(page.nextCursor()).sortValue()).isEqualTo("2");
        }

        @Test
        void noExtraRowMeansLastPage() {
            CursorPage<Row> page = CursorPage.of(rows, 3, r -> new Cursor(String.valueOf(r.value()), r.id()));

            assertThat(page.items()).hasSize(3);
            assertThat(page.hasMore()).isFalse();
        }
    }
}
