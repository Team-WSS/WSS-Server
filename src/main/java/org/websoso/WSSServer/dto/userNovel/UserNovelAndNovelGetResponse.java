package org.websoso.WSSServer.dto.userNovel;

import java.time.LocalDate;
import java.util.List;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.library.domain.AttractivePoint;
import org.websoso.WSSServer.library.domain.Keyword;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.library.domain.UserNovel;
import org.websoso.WSSServer.library.domain.UserNovelAttractivePoint;
import org.websoso.WSSServer.library.domain.UserNovelKeyword;
import org.websoso.WSSServer.novel.domain.NovelStatistics;

public record UserNovelAndNovelGetResponse(
        Long userNovelId,
        Long novelId,
        String title,
        String author,
        String novelImage,
        Float novelRating,
        String readStatus,
        Boolean isInterest,
        Float userNovelRating,
        List<String> attractivePoints,
        LocalDate startDate,
        LocalDate endDate,
        List<String> keywords,
        List<String> myFeeds,
        ContentType contentType
) {
    public static UserNovelAndNovelGetResponse from(
            UserNovel userNovel,
            Float ignoredNovelRatingAvg,
            List<String> feeds
    ) {
        return from(userNovel, feeds);
    }

    // 서재 작품과 작품 통계·매력 포인트·키워드·내 피드로 서재 항목 응답(작품 유형 포함)을 만든다.
    public static UserNovelAndNovelGetResponse from(UserNovel userNovel, List<String> feeds) {
        Novel novel = userNovel.getNovel();
        NovelStatistics statistics = novel.getNovelStatistics();
        float novelRating = statistics == null
                ? 0.0f
                : Math.round(statistics.getAverageRating().floatValue() * 10.0f) / 10.0f;

        List<String> attractivePoints = userNovel.getUserNovelAttractivePoints().stream()
                .map(UserNovelAttractivePoint::getAttractivePoint)
                .map(AttractivePoint::getAttractivePointName)
                .toList();

        List<String> keywords = userNovel.getUserNovelKeywords().stream()
                .map(UserNovelKeyword::getKeyword)
                .map(Keyword::getKeywordName)
                .toList();

        return new UserNovelAndNovelGetResponse(
                userNovel.getUserNovelId(),
                novel.getNovelId(),
                novel.getTitle(),
                novel.getAuthor(),
                novel.getNovelImage(),
                novelRating,
                userNovel.getStatus() != null
                        ? userNovel.getStatus().name()
                        : null,
                userNovel.getIsInterest(),
                userNovel.getUserNovelRating(),
                attractivePoints,
                userNovel.getStartDate(),
                userNovel.getEndDate(),
                keywords,
                feeds,
                novel.getContentType()
        );
    }
}
