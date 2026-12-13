package org.websoso.WSSServer.domain.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContentTypeFilterTest {

    @DisplayName("ALL은 모든 작품 유형, NOVEL·WEBTOON은 해당 유형 하나로 바꾼다")
    @Test
    void convertsFilterToContentTypes() {
        assertThat(ContentTypeFilter.toContentTypes(ContentTypeFilter.ALL))
                .containsExactly(ContentType.NOVEL, ContentType.WEBTOON);
        assertThat(ContentTypeFilter.toContentTypes(ContentTypeFilter.NOVEL)).containsExactly(ContentType.NOVEL);
        assertThat(ContentTypeFilter.toContentTypes(ContentTypeFilter.WEBTOON)).containsExactly(ContentType.WEBTOON);
    }

    @DisplayName("파라미터를 보내지 않으면 null을 돌려줘 각 API의 기본값을 따르게 한다")
    @Test
    void returnsNullWhenOmitted() {
        assertThat(ContentTypeFilter.toContentTypes(null)).isNull();
    }
}
