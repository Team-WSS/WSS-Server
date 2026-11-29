package org.websoso.WSSServer.feed.feed.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionDetailResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionSummaryResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedInfo;
import org.websoso.WSSServer.feed.feed.controller.dto.UserFeedGetResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.PopularFeedGetResponse;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.repository.FeedCollectionQueryRepository;
import org.websoso.WSSServer.feed.feed.repository.projection.FeedCollectionRow;
import org.websoso.WSSServer.feed.feed.repository.projection.FeedInfoRow;
import org.websoso.WSSServer.feed.feed.repository.FeedQueryRepository;
import org.websoso.WSSServer.feed.feed.repository.projection.PopularFeedInfoRow;
import org.websoso.WSSServer.feed.feed.repository.projection.UserFeedInfoRow;

@Service
@RequiredArgsConstructor
public class FeedQueryService {

    private final FeedQueryRepository feedQueryRepository;
    private final FeedCollectionQueryRepository feedCollectionQueryRepository;

    @Transactional(readOnly = true)
    public List<FeedInfo> findFeedInfoRows(List<Feed> feeds, Long userId) {
        List<Long> feedIds = feeds.stream()
                .map(Feed::getFeedId)
                .toList();

        Map<Long, FeedInfoRow> feedInfoRowMap = feedQueryRepository.findFeedInfoRows(feedIds, userId).stream()
                .collect(Collectors.toMap(FeedInfoRow::feedId, Function.identity()));
        Map<Long, FeedCollectionRow> collectionRowMap = findFeedCollectionRows(feeds, userId);

        return feedIds.stream()
                .map(feedInfoRowMap::get)
                .filter(Objects::nonNull)
                .map(row -> row.toResponse().withCollection(toSummary(collectionRowMap.get(row.feedId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserFeedGetResponse> findUserFeedRows(List<Feed> feeds, Long visitorId) {
        List<Long> feedIds = feeds.stream()
                .map(Feed::getFeedId)
                .toList();

        Map<Long, UserFeedInfoRow> userFeedInfoRowMap = feedQueryRepository.findUserFeedInfoRows(feedIds, visitorId).stream()
                .collect(Collectors.toMap(UserFeedInfoRow::feedId, Function.identity()));
        Map<Long, FeedCollectionRow> collectionRowMap = findFeedCollectionRows(feeds, visitorId);

        return feedIds.stream()
                .map(userFeedInfoRowMap::get)
                .filter(Objects::nonNull)
                .map(row -> row.toResponse().withCollection(toSummary(collectionRowMap.get(row.feedId()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PopularFeedGetResponse> findPopularFeedRows(List<Feed> feeds, Long userId) {
        List<Long> feedIds = feeds.stream()
                .map(Feed::getFeedId)
                .toList();

        Map<Long, PopularFeedInfoRow> popularFeedInfoRowMap = feedQueryRepository
                .findPopularFeedInfoRowsByFeedIds(feedIds, userId).stream()
                .collect(Collectors.toMap(PopularFeedInfoRow::feedId, Function.identity()));

        return feedIds.stream()
                .map(popularFeedInfoRowMap::get)
                .filter(Objects::nonNull)
                .map(PopularFeedInfoRow::toResponse)
                .toList();
    }

    /**
     * 피드 상세의 연결 컬렉션을 조회 시점의 공개·삭제·차단 상태로 판단해 돌려준다.
     * 컬렉션을 연결하지 않은 피드는 조회 없이 {@code null}이다.
     */
    @Transactional(readOnly = true)
    public FeedCollectionDetailResponse findFeedCollectionDetail(Feed feed, Long viewerId) {
        if (feed.getCollectionId() == null) {
            return null;
        }

        return feedCollectionQueryRepository.findFeedCollectionRows(List.of(feed.getFeedId()), viewerId).stream()
                .findFirst()
                .map(FeedCollectionRow::toDetail)
                .orElseGet(FeedCollectionDetailResponse::unavailable);
    }

    // 페이지에서 컬렉션을 연결한 피드만 모아 한 번에 읽는다. 연결한 피드가 없으면 조회하지 않는다.
    private Map<Long, FeedCollectionRow> findFeedCollectionRows(List<Feed> feeds, Long viewerId) {
        List<Long> linkedFeedIds = feeds.stream()
                .filter(feed -> feed.getCollectionId() != null)
                .map(Feed::getFeedId)
                .toList();

        if (linkedFeedIds.isEmpty()) {
            return Map.of();
        }

        return feedCollectionQueryRepository.findFeedCollectionRows(linkedFeedIds, viewerId).stream()
                .collect(Collectors.toMap(FeedCollectionRow::feedId, Function.identity()));
    }

    // 컬렉션을 연결하지 않은 피드는 행이 없으므로 null(미연결)이다.
    private FeedCollectionSummaryResponse toSummary(FeedCollectionRow row) {
        return row == null ? null : row.toSummary();
    }

}
