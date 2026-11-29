package org.websoso.WSSServer.feed.feed.repository;

import java.util.List;
import org.websoso.WSSServer.feed.feed.repository.projection.FeedCollectionRow;

public interface FeedCollectionQueryRepository {

    /**
     * 컬렉션을 연결한 피드들의 연결 컬렉션 정보와 차단 판단 값을 한 번의 쿼리로 읽는다.
     * 컬렉션을 연결하지 않은 피드는 결과에 없다. 피드 수에 비례해 쿼리가 늘지 않는다.
     *
     * @param viewerId 조회자. 비로그인 조회면 {@code null}이며 조회자 차단은 판단하지 않는다.
     */
    List<FeedCollectionRow> findFeedCollectionRows(List<Long> feedIds, Long viewerId);
}
