package org.websoso.WSSServer.feed.feed.controller.dto;

import java.util.List;

/**
 * 피드 상세에 표시하는 연결 컬렉션.
 * <p>
 * 피드에 컬렉션을 연결하지 않았으면 이 객체 자체가 {@code null}이다. 연결했지만 컬렉션이 삭제·비공개됐거나
 * 피드 작성자·조회자와 컬렉션 소유자가 차단 관계이면 {@code isAvailable=false}이고 나머지 값은 모두 {@code null}이다.
 * {@code novelImages}는 컬렉션에 저장된 표시 순서 앞에서부터 최대 5개 작품의 이미지다. 컬렉션 목록의 미리보기와
 * 같은 규칙이며, 대표 작품을 따로 앞에 두거나 빼지 않는다. 작품이 5개보다 적으면 실제 개수만 담는다.
 */
public record FeedCollectionDetailResponse(
        Boolean isAvailable,
        Long collectionId,
        String collectionName,
        String collectionDescription,
        Integer novelCount,
        List<String> novelImages
) {

    public static FeedCollectionDetailResponse available(Long collectionId, String collectionName,
                                                         String collectionDescription, Integer novelCount,
                                                         List<String> novelImages) {
        return new FeedCollectionDetailResponse(true, collectionId, collectionName, collectionDescription, novelCount,
                novelImages);
    }

    public static FeedCollectionDetailResponse unavailable() {
        return new FeedCollectionDetailResponse(false, null, null, null, null, null);
    }
}
