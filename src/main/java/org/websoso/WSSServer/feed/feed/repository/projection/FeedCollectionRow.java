package org.websoso.WSSServer.feed.feed.repository.projection;

import java.util.List;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionDetailResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionSummaryResponse;

/**
 * 컬렉션을 연결한 피드 한 건의 연결 컬렉션 정보와 사용 가능 여부 판단 값.
 * <p>
 * 피드 기준으로 한 행이므로 같은 컬렉션을 여러 피드가 연결해도 피드마다 작성자 차단 여부를 따로 판단한다.
 * 컬렉션이 삭제됐으면 컬렉션 값은 모두 {@code null}이다.
 *
 * @param collectionId        실제로 존재하는 컬렉션의 식별자. 삭제된 컬렉션이면 {@code null}이다.
 * @param isBlockedWithWriter 피드 작성자와 컬렉션 소유자가 어느 방향이든 차단 관계인지
 * @param isBlockedWithViewer 조회자와 컬렉션 소유자가 어느 방향이든 차단 관계인지. 비로그인 조회는 항상 {@code false}다.
 */
public record FeedCollectionRow(
        Long feedId,
        Long collectionId,
        String collectionName,
        String collectionDescription,
        Boolean isPublic,
        Long novelCount,
        Boolean isBlockedWithWriter,
        Boolean isBlockedWithViewer
) {

    /**
     * 요청 시점의 값으로 판단한다. 존재하고, 공개이고, 피드 작성자·조회자 누구와도 차단 관계가 아니어야 사용할 수 있다.
     * 컬렉션 소유자 본인이 보는 비공개 컬렉션도 피드에서는 사용할 수 없다.
     */
    public boolean isAvailable() {
        return collectionId != null
                && Boolean.TRUE.equals(isPublic)
                && !Boolean.TRUE.equals(isBlockedWithWriter)
                && !Boolean.TRUE.equals(isBlockedWithViewer);
    }

    public FeedCollectionSummaryResponse toSummary() {
        if (!isAvailable()) {
            return FeedCollectionSummaryResponse.unavailable();
        }

        return FeedCollectionSummaryResponse.available(collectionId, collectionName, toInteger(novelCount));
    }

    /**
     * 작품 이미지는 이 행이 읽지 않는다. 사용 가능한 컬렉션일 때만 호출하는 쪽이 미리보기를 따로 읽어 넘긴다.
     */
    public FeedCollectionDetailResponse toDetail(List<String> novelImages) {
        if (!isAvailable()) {
            return FeedCollectionDetailResponse.unavailable();
        }

        return FeedCollectionDetailResponse.available(collectionId, collectionName, collectionDescription,
                toInteger(novelCount), novelImages);
    }

    private static Integer toInteger(Long value) {
        return value == null ? 0 : value.intValue();
    }
}
