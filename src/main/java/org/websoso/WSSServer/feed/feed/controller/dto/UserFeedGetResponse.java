package org.websoso.WSSServer.feed.feed.controller.dto;

public record UserFeedGetResponse(
        Long feedId,
        String feedContent,
        String createdDate,
        Boolean isSpoiler,
        Boolean isModified,
        Boolean isLiked,
        Integer likeCount,
        Integer commentCount,
        Long novelId,
        String title,
        Float novelRating,
        Long novelRatingCount,
        Boolean isPublic,
        String genre,
        Float userNovelRating,
        String thumbnailUrl,
        Integer imageCount,
        Float feedWriterNovelRating,
        FeedCollectionSummaryResponse collection
) {

    /**
     * 연결 컬렉션은 피드 행과 별도로 페이지 단위로 한 번에 읽으므로, 읽은 뒤 이 메서드로 채운다.
     */
    public UserFeedGetResponse withCollection(FeedCollectionSummaryResponse collection) {
        return new UserFeedGetResponse(feedId, feedContent, createdDate, isSpoiler, isModified, isLiked, likeCount,
                commentCount, novelId, title, novelRating, novelRatingCount, isPublic, genre, userNovelRating,
                thumbnailUrl, imageCount, feedWriterNovelRating, collection);
    }

}
