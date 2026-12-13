package org.websoso.WSSServer.feed.feed.controller.dto;

import java.util.List;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.domain.FeedImage;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.library.domain.UserNovel;
import org.websoso.WSSServer.dto.user.UserBasicInfo;
import org.websoso.WSSServer.util.TimeFormatUtil;
import org.websoso.support.logging.masking.MaskingPolicy;
import org.websoso.support.logging.masking.SensitiveData;

public record FeedGetResponse(
        Long userId,
        @SensitiveData(MaskingPolicy.NAME)
        String nickname,
        String avatarImage,
        Long feedId,
        String createdDate,
        String feedContent,
        Integer likeCount,
        Boolean isLiked,
        Integer commentCount,
        Long novelId,
        String title,
        Integer novelRatingCount,
        Float novelRating,
        Boolean isSpoiler,
        Boolean isModified,
        Boolean isMyFeed,
        Boolean isPublic,
        List<String> images,
        String novelThumbnailImage,
        String novelGenre,
        String novelAuthor,
        Float feedWriterNovelRating,
        String novelDescription,
        ContentType novelContentType,
        FeedCollectionDetailResponse collection
) {
    // 피드와 연결 작품(유형 포함)·연결 컬렉션으로 피드 상세 응답을 만든다. 연결 작품이 없으면 작품 필드는 null이다.
    public static FeedGetResponse of(Feed feed, UserBasicInfo feedUserBasicInfo, Novel novel, Boolean isLiked,
                                     Boolean isMyFeed, Integer commentCount, FeedCollectionDetailResponse collection) {
        String title = null;
        Integer novelRatingCount = null;
        Float novelRating = null;
        String novelThumbnailImage = null;
        String novelGenre = null;
        String novelAuthor = null;
        Float feedWriterNovelRating = null;
        String novelDescription = null;
        ContentType novelContentType = null;

        if (novel != null) {
            List<UserNovel> userNovels = novel.getUserNovels().stream()
                    .filter(un -> un.getUserNovelRating() > 0.0)
                    .toList();
            title = novel.getTitle();
            novelRatingCount = userNovels.size();
            novelRating = calculateNovelRating(
                    (float) userNovels.stream()
                            .map(UserNovel::getUserNovelRating)
                            .mapToDouble(d -> d).sum(),
                    novelRatingCount);
            novelThumbnailImage = novel.getNovelImage();
            novelGenre = novel.getNovelGenres().get(0).getGenre().getGenreName();
            novelAuthor = novel.getAuthor();
            feedWriterNovelRating = getFeedWriterNovelRating(novel, feed.getUser().getUserId());
            novelDescription = novel.getNovelDescription();
            novelContentType = novel.getContentType();
        }

        List<String> imageUrls = feed.getImages().stream()
                .map(FeedImage::getUrl)
                .toList();

        return new FeedGetResponse(
                feedUserBasicInfo.userId(),
                feedUserBasicInfo.nickname(),
                feedUserBasicInfo.avatarImage(),
                feed.getFeedId(),
                TimeFormatUtil.formatRelativeDateTime(feed.getCreatedDate()),
                feed.getFeedContent(),
                feed.getLikes().size(),
                isLiked,
                commentCount,
                feed.getNovelId(),
                title,
                novelRatingCount,
                novelRating,
                feed.getIsSpoiler(),
                !feed.getCreatedDate().equals(feed.getModifiedDate()),
                isMyFeed,
                feed.getIsPublic(),
                imageUrls,
                novelThumbnailImage,
                novelGenre,
                novelAuthor,
                feedWriterNovelRating,
                novelDescription,
                novelContentType,
                collection
        );
    }

    private static Float calculateNovelRating(Float novelRatingSum, Integer novelRatingCount) {
        if (novelRatingCount == 0) {
            return 0.0f;
        }
        return Math.round((novelRatingSum / (float) novelRatingCount) * 10) / 10.0f;
    }

    private static Float getFeedWriterNovelRating(Novel novel, Long feedWriterId) {
        if (novel == null) {
            return null;
        }

        return novel.getUserNovels()
                .stream()
                .filter(userNovel -> userNovel.getUser().getUserId().equals(feedWriterId))
                .findFirst()
                .map(userNovel -> userNovel.isOnlyInterested() ? null : userNovel.getUserNovelRating())
                .orElse(null);
    }
}
