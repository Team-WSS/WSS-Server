package org.websoso.WSSServer.library.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.websoso.WSSServer.library.domain.QUserNovel.userNovel;
import static org.websoso.WSSServer.novel.domain.QNovel.novel;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.library.domain.UserNovel;
import org.websoso.WSSServer.library.repository.cursor.UserNovelCursor;

/**
 * 사용자 서재의 날짜순 커서 조건을 검증한다.
 */
class UserNovelCustomRepositoryImplTest {

    private static final LocalDateTime CREATED_DATE = LocalDateTime.of(2026, 1, 1, 0, 0);
    private final UserNovelCustomRepositoryImpl repository = new UserNovelCustomRepositoryImpl(null);

    // 날짜가 없는 커서 이후 항목을 등록일과 식별자 내림차순으로 조회하는지 검증한다.
    @Test
    @DisplayName("날짜가 없는 항목은 등록 최신순 커서를 적용한다")
    void createReadDateCursorConditionWithoutReadDate() {
        UserNovelCursor cursor = createCursor(null);

        BooleanExpression condition = ReflectionTestUtils.invokeMethod(
                repository, "readDateCursorCondition", cursor);

        assertThat(condition).isNotNull();
        assertThat(condition.toString())
                .contains("startDate", "endDate", "createdDate", "userNovelId");
    }

    // 날짜가 있는 커서 이후 항목을 독서 날짜와 식별자 내림차순으로 조회하는지 검증한다.
    @Test
    @DisplayName("날짜가 있는 항목은 상태별 독서 날짜 커서를 적용한다")
    void createReadDateCursorConditionWithReadDate() {
        UserNovelCursor cursor = createCursor(LocalDate.of(2026, 1, 1));

        BooleanExpression condition = ReflectionTestUtils.invokeMethod(
                repository, "readDateCursorCondition", cursor);

        assertThat(condition).isNotNull();
        assertThat(condition.toString())
                .contains("status", "WATCHING", "startDate", "endDate", "userNovelId")
                .doesNotContain("createdDate");
    }

    // 서재는 사용자 본인의 기록이라 유형을 생략하면 웹툰도 함께 조회하고, 보내면 해당 유형만 조회하는지 검증한다.
    @Test
    @DisplayName("작품 유형을 보내면 해당 유형만, 생략하면 모든 유형을 조회한다")
    void appliesContentTypeFilterOnlyWhenRequested() {
        JPAQuery<UserNovel> filtered = libraryQuery();
        JPAQuery<UserNovel> unfiltered = libraryQuery();

        ReflectionTestUtils.invokeMethod(repository, "applyFiltersV2", filtered,
                null, null, null, null, null, null, null, null, null, List.of(ContentType.WEBTOON));
        ReflectionTestUtils.invokeMethod(repository, "applyFiltersV2", unfiltered,
                null, null, null, null, null, null, null, null, null, null);

        assertThat(filtered.toString()).contains("where novel.contentType");
        assertThat(unfiltered.toString()).doesNotContain("contentType");
    }

    // 서재 작품과 작품을 조인한 필터 적용 대상 쿼리를 만든다.
    private JPAQuery<UserNovel> libraryQuery() {
        return new JPAQuery<UserNovel>().select(userNovel).from(userNovel).join(userNovel.novel, novel);
    }

    // 날짜순 커서 조건 테스트에 필요한 커서를 생성한다.
    private UserNovelCursor createCursor(LocalDate readDate) {
        return new UserNovelCursor(0.0f, CREATED_DATE, 1L, false, readDate, "제목");
    }
}
