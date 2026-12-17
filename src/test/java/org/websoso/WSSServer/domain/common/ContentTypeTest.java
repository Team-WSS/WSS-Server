package org.websoso.WSSServer.domain.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.websoso.WSSServer.domain.common.ContentType.NOVEL;
import static org.websoso.WSSServer.domain.common.ContentType.WEBTOON;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContentTypeTest {

    @DisplayName("유형을 보내지 않은 출시 앱 요청은 소설만 조회한다")
    @Test
    void returnsNovelOnlyWhenNotRequested() {
        assertThat(ContentType.orNovelOnly(null)).containsExactly(NOVEL);
        assertThat(ContentType.orNovelOnly(List.of())).containsExactly(NOVEL);
    }

    @DisplayName("요청한 유형은 중복 없이 그대로 조회한다")
    @Test
    void keepsRequestedTypesWithoutDuplicates() {
        assertThat(ContentType.orNovelOnly(List.of(WEBTOON, NOVEL, WEBTOON))).containsExactly(WEBTOON, NOVEL);
    }
}
