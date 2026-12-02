package org.websoso.WSSServer.feed.feed.application;

import static org.websoso.WSSServer.feed.feed.exception.CustomFeedError.PRIVATE_COLLECTION_LINK;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.websoso.WSSServer.collection.domain.CollectionAccess;
import org.websoso.WSSServer.collection.service.CollectionService;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCreateRequest;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCreateResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedImageCreateRequest;
import org.websoso.WSSServer.feed.feed.event.FeedImageDeleteEvent;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedImageUpdateRequest;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedUpdateRequest;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.domain.FeedImage;
import org.websoso.WSSServer.feed.feed.exception.CustomFeedException;
import org.websoso.WSSServer.feed.comment.service.CommentServiceImpl;
import org.websoso.WSSServer.feed.feed.service.FeedImageService;
import org.websoso.WSSServer.feed.feed.service.FeedLikeService;
import org.websoso.WSSServer.feed.feed.service.FeedServiceImpl;
import org.websoso.WSSServer.novel.service.NovelServiceImpl;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.BlockService;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FeedManagementApplication {

    private final FeedServiceImpl feedService;
    private final FeedLikeService feedLikeService;
    private final CommentServiceImpl commentService;
    private final NovelServiceImpl novelService;
    private final FeedImageService feedImageService;
    private final CollectionService collectionService;
    private final BlockService blockService;

    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public FeedCreateResponse create(User user, FeedCreateRequest request, FeedImageCreateRequest imagesRequest) {

        // 입력한 소설이 존재하는지만 체크 (트랜잭션을 여기서는 잠글 필요가 없음?)
        novelService.validateNovelExistsIfPresent(request.novelId());

        // 연결할 컬렉션이 있으면 이미지 업로드 전에 연결 가능한지 검증
        validateLinkableCollectionIfPresent(user.getUserId(), request.collectionId());

        // 이미지 업로드
        List<FeedImage> feedImages = feedImageService.processFeedImages(imagesRequest.images());

        // 피드 객체 생성
        Feed feed = Feed.create(request.feedContent(), request.novelId(), request.collectionId(), request.isSpoiler(),
                request.isPublic(), user, feedImages);

        // 피드 저장
        feedService.createFeed(feed);

        // 반환
        return FeedCreateResponse.of(feedImages);
    }

    @Transactional
    public FeedCreateResponse update(User user, Long feedId, FeedUpdateRequest request, FeedImageUpdateRequest imagesRequest) {

        // 사용자가 작성한 피드인지 확인
        Feed feed = feedService.getOwnedFeedOrException(feedId, user.getUserId());

        // 기존 이미지를 임시 저장
        List<FeedImage> oldImages = new ArrayList<>(feed.getImages());

        // 소설이 변경된 경우 존재하는 소설인지 체크
        if (feed.isNovelChanged(request.novelId())) {
            novelService.validateNovelExistsIfPresent(request.novelId());
        }

        // 컬렉션을 새로 연결하거나 바꾼 경우에만 연결 가능한지 검증 (같은 컬렉션 유지와 연결 해제는 검증하지 않음)
        if (feed.isCollectionChanged(request.collectionId())) {
            validateLinkableCollectionIfPresent(user.getUserId(), request.collectionId());
        }

        // 이미지 업로드
        List<FeedImage> feedImages = feedImageService.processFeedImages(imagesRequest.images());

        // 피드 업데이트
        feed.updateFeed(request.feedContent(), request.isSpoiler(), request.isPublic(), request.novelId(),
                request.collectionId(), feedImages);

        // 과거 이미지를 String 리스트로 변환 및 이벤트 리스너를 통해 커밋시 삭제
        List<String> oldImageUrls = oldImages.stream().map(FeedImage::getUrl).toList();
        eventPublisher.publishEvent(new FeedImageDeleteEvent(oldImageUrls));

        return FeedCreateResponse.of(feedImages);
    }

    @Transactional
    public void delete(User user, Long feedId) {

        // 사용자가 작성한 피드인지 확인
        Feed feed = feedService.getOwnedFeedOrException(feedId, user.getUserId());

        // 댓글 삭제 (댓글 / 신고 내역)
        commentService.deleteByFeedId(feed.getFeedId());

        // 좋아요 내역 삭제
        feedLikeService.deleteByFeedId(feed.getFeedId());

        // 피드 삭제
        feedService.delete(feed);
    }

    /**
     * 존재하는 공개 컬렉션만 연결할 수 있다. 작성자 본인의 비공개 컬렉션도 연결할 수 없다.
     * 피드 작성자와 컬렉션 소유자가 어느 방향이든 차단 관계면 연결할 수 없다.
     * 이미지 업로드와 피드 변경보다 먼저 호출해, 거부된 요청이 부분 부작용을 남기지 않게 한다.
     */
    private void validateLinkableCollectionIfPresent(Long writerId, Long collectionId) {
        if (collectionId == null) {
            return;
        }

        CollectionAccess collection = collectionService.getCollectionAccessOrException(collectionId);

        if (!collection.isPublic()) {
            throw new CustomFeedException(PRIVATE_COLLECTION_LINK, "only a public collection can be linked to a feed");
        }

        blockService.validateNotBlocked(writerId, collection.ownerId());
    }

}
