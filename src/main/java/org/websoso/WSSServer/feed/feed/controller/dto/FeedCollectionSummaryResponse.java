package org.websoso.WSSServer.feed.feed.controller.dto;

/**
 * 피드 목록 카드에 표시하는 연결 컬렉션.
 * <p>
 * 피드에 컬렉션을 연결하지 않았으면 이 객체 자체가 {@code null}이다. 연결했지만 컬렉션이 삭제·비공개됐거나
 * 피드 작성자·조회자와 컬렉션 소유자가 차단 관계이면 {@code isAvailable=false}이고 나머지 값은 모두 {@code null}이다.
 * 사용할 수 없는 컬렉션의 식별자는 내보내지 않으므로 컬렉션 상세로 이동할 수 없다.
 */
public record FeedCollectionSummaryResponse(
        Boolean isAvailable,
        Long collectionId,
        String collectionName,
        Integer novelCount
) {

    public static FeedCollectionSummaryResponse available(Long collectionId, String collectionName, Integer novelCount) {
        return new FeedCollectionSummaryResponse(true, collectionId, collectionName, novelCount);
    }

    public static FeedCollectionSummaryResponse unavailable() {
        return new FeedCollectionSummaryResponse(false, null, null, null);
    }
}
