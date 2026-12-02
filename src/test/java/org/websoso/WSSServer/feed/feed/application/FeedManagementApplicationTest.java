package org.websoso.WSSServer.feed.feed.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.websoso.WSSServer.collection.exception.CustomCollectionError.COLLECTION_NOT_FOUND;
import static org.websoso.WSSServer.feed.feed.exception.CustomFeedError.PRIVATE_COLLECTION_LINK;
import static org.websoso.WSSServer.user.exception.CustomBlockError.BLOCKED_USER_ACCESS;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.websoso.WSSServer.collection.domain.CollectionAccess;
import org.websoso.WSSServer.collection.exception.CustomCollectionException;
import org.websoso.WSSServer.collection.service.CollectionService;
import org.websoso.WSSServer.feed.comment.service.CommentServiceImpl;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCreateRequest;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedImageCreateRequest;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedImageUpdateRequest;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedUpdateRequest;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.domain.FeedImage;
import org.websoso.WSSServer.feed.feed.event.FeedImageDeleteEvent;
import org.websoso.WSSServer.feed.feed.exception.CustomFeedException;
import org.websoso.WSSServer.feed.feed.service.FeedImageService;
import org.websoso.WSSServer.feed.feed.service.FeedLikeService;
import org.websoso.WSSServer.feed.feed.service.FeedServiceImpl;
import org.websoso.WSSServer.novel.service.NovelServiceImpl;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.exception.CustomBlockException;
import org.websoso.WSSServer.user.service.BlockService;

/**
 * 피드 생성·수정의 컬렉션 연결 검증을 확인한다. 연결할 수 없는 컬렉션은 이미지 업로드, 피드 저장·변경,
 * 기존 이미지 삭제 이벤트보다 먼저 거부해야 한다.
 */
@ExtendWith(MockitoExtension.class)
class FeedManagementApplicationTest {

    private static final long WRITER_ID = 1L;
    private static final long OTHER_ID = 2L;
    private static final long FEED_ID = 10L;
    private static final long NOVEL_ID = 20L;
    private static final long COLLECTION_ID = 30L;
    private static final long OTHER_COLLECTION_ID = 31L;

    @InjectMocks
    private FeedManagementApplication application;

    @Mock
    private FeedServiceImpl feedService;

    @Mock
    private FeedLikeService feedLikeService;

    @Mock
    private CommentServiceImpl commentService;

    @Mock
    private NovelServiceImpl novelService;

    @Mock
    private FeedImageService feedImageService;

    @Mock
    private CollectionService collectionService;

    @Mock
    private BlockService blockService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final User writer = user(WRITER_ID);
    private final List<MultipartFile> images = List.of(
            new MockMultipartFile("images", "a.png", "image/png", new byte[]{1}));

    @DisplayName("컬렉션 ID를 생략하면 컬렉션을 연결하지 않고 생성한다")
    @Test
    void createsFeedWithoutCollection() {
        application.create(writer, createRequest(null, null), new FeedImageCreateRequest(null));

        assertThat(savedFeed().getCollectionId()).isNull();
        then(collectionService).should(never()).getCollectionAccessOrException(anyLong());
    }

    @DisplayName("본인의 공개 컬렉션을 연결해 생성한다")
    @Test
    void createsFeedWithOwnPublicCollection() {
        givenCollection(COLLECTION_ID, WRITER_ID, true);

        application.create(writer, createRequest(null, COLLECTION_ID), new FeedImageCreateRequest(null));

        assertThat(savedFeed().getCollectionId()).isEqualTo(COLLECTION_ID);
        then(blockService).should().validateNotBlocked(WRITER_ID, WRITER_ID);
    }

    @DisplayName("타인의 공개 컬렉션과 작품을 함께 연결해 생성한다")
    @Test
    void createsFeedWithNovelAndOthersPublicCollection() {
        givenCollection(COLLECTION_ID, OTHER_ID, true);

        application.create(writer, createRequest(NOVEL_ID, COLLECTION_ID), new FeedImageCreateRequest(null));

        Feed saved = savedFeed();
        assertThat(saved.getNovelId()).isEqualTo(NOVEL_ID);
        assertThat(saved.getCollectionId()).isEqualTo(COLLECTION_ID);
        then(novelService).should().validateNovelExistsIfPresent(NOVEL_ID);
        then(blockService).should().validateNotBlocked(WRITER_ID, OTHER_ID);
    }

    @DisplayName("본인의 비공개 컬렉션은 이미지 업로드와 저장 전에 거부한다")
    @Test
    void rejectsOwnPrivateCollectionOnCreate() {
        givenCollection(COLLECTION_ID, WRITER_ID, false);

        assertThatThrownBy(() -> application.create(writer, createRequest(null, COLLECTION_ID),
                new FeedImageCreateRequest(images)))
                .isInstanceOf(CustomFeedException.class)
                .extracting("iCustomError").isEqualTo(PRIVATE_COLLECTION_LINK);

        thenNothingWasCreated();
    }

    @DisplayName("타인의 비공개 컬렉션은 이미지 업로드와 저장 전에 거부한다")
    @Test
    void rejectsOthersPrivateCollectionOnCreate() {
        givenCollection(COLLECTION_ID, OTHER_ID, false);

        assertThatThrownBy(() -> application.create(writer, createRequest(null, COLLECTION_ID),
                new FeedImageCreateRequest(images)))
                .isInstanceOf(CustomFeedException.class)
                .extracting("iCustomError").isEqualTo(PRIVATE_COLLECTION_LINK);

        thenNothingWasCreated();
    }

    @DisplayName("존재하지 않는 컬렉션은 이미지 업로드와 저장 전에 거부한다")
    @Test
    void rejectsUnknownCollectionOnCreate() {
        given(collectionService.getCollectionAccessOrException(COLLECTION_ID))
                .willThrow(new CustomCollectionException(COLLECTION_NOT_FOUND, "not found"));

        assertThatThrownBy(() -> application.create(writer, createRequest(null, COLLECTION_ID),
                new FeedImageCreateRequest(images)))
                .isInstanceOf(CustomCollectionException.class)
                .extracting("iCustomError").isEqualTo(COLLECTION_NOT_FOUND);

        thenNothingWasCreated();
    }

    @DisplayName("피드 작성자와 컬렉션 소유자가 차단 관계면 이미지 업로드와 저장 전에 거부한다")
    @Test
    void rejectsBlockedOwnersCollectionOnCreate() {
        givenCollection(COLLECTION_ID, OTHER_ID, true);
        givenBlocked(WRITER_ID, OTHER_ID);

        assertThatThrownBy(() -> application.create(writer, createRequest(null, COLLECTION_ID),
                new FeedImageCreateRequest(images)))
                .isInstanceOf(CustomBlockException.class)
                .extracting("iCustomError").isEqualTo(BLOCKED_USER_ACCESS);

        thenNothingWasCreated();
    }

    @DisplayName("수정에서 컬렉션을 새로 연결한다")
    @Test
    void linksCollectionOnUpdate() {
        Feed feed = givenOwnedFeed(null, null);
        givenCollection(COLLECTION_ID, OTHER_ID, true);

        application.update(writer, FEED_ID, updateRequest(NOVEL_ID, COLLECTION_ID), new FeedImageUpdateRequest(null));

        assertThat(feed.getCollectionId()).isEqualTo(COLLECTION_ID);
        assertThat(feed.getNovelId()).isEqualTo(NOVEL_ID);
        assertThat(feed.getFeedContent()).isEqualTo("new content");
    }

    @DisplayName("수정에서 다른 공개 컬렉션으로 교체한다")
    @Test
    void replacesCollectionOnUpdate() {
        Feed feed = givenOwnedFeed(null, COLLECTION_ID);
        givenCollection(OTHER_COLLECTION_ID, OTHER_ID, true);

        application.update(writer, FEED_ID, updateRequest(null, OTHER_COLLECTION_ID), new FeedImageUpdateRequest(null));

        assertThat(feed.getCollectionId()).isEqualTo(OTHER_COLLECTION_ID);
    }

    @DisplayName("수정에서 컬렉션 ID를 생략하거나 null로 보내면 검증 없이 연결을 해제한다")
    @Test
    void unlinksCollectionOnUpdate() {
        Feed feed = givenOwnedFeed(NOVEL_ID, COLLECTION_ID);

        application.update(writer, FEED_ID, updateRequest(NOVEL_ID, null), new FeedImageUpdateRequest(null));

        assertThat(feed.getCollectionId()).isNull();
        assertThat(feed.getNovelId()).isEqualTo(NOVEL_ID);
        then(collectionService).should(never()).getCollectionAccessOrException(anyLong());
    }

    @DisplayName("같은 컬렉션을 유지하는 수정은 컬렉션이 비공개·삭제·차단돼도 다시 검증하지 않고 본문을 수정한다")
    @Test
    void keepsSameCollectionWithoutRevalidation() {
        Feed feed = givenOwnedFeed(null, COLLECTION_ID);

        application.update(writer, FEED_ID, updateRequest(null, COLLECTION_ID), new FeedImageUpdateRequest(null));

        assertThat(feed.getCollectionId()).isEqualTo(COLLECTION_ID);
        assertThat(feed.getFeedContent()).isEqualTo("new content");
        then(collectionService).should(never()).getCollectionAccessOrException(anyLong());
        then(blockService).should(never()).validateNotBlocked(any(), any());
    }

    @DisplayName("비공개 컬렉션으로 바꾸는 수정은 피드·이미지를 그대로 두고 업로드와 삭제 이벤트 없이 거부한다")
    @Test
    void rejectsPrivateCollectionOnUpdateWithoutSideEffects() {
        Feed feed = givenOwnedFeed(NOVEL_ID, COLLECTION_ID);
        givenCollection(OTHER_COLLECTION_ID, OTHER_ID, false);

        assertThatThrownBy(() -> application.update(writer, FEED_ID, updateRequest(null, OTHER_COLLECTION_ID),
                new FeedImageUpdateRequest(images)))
                .isInstanceOf(CustomFeedException.class)
                .extracting("iCustomError").isEqualTo(PRIVATE_COLLECTION_LINK);

        thenFeedIsUnchanged(feed);
    }

    @DisplayName("존재하지 않는 컬렉션으로 바꾸는 수정은 부작용 없이 거부한다")
    @Test
    void rejectsUnknownCollectionOnUpdateWithoutSideEffects() {
        Feed feed = givenOwnedFeed(NOVEL_ID, COLLECTION_ID);
        given(collectionService.getCollectionAccessOrException(OTHER_COLLECTION_ID))
                .willThrow(new CustomCollectionException(COLLECTION_NOT_FOUND, "not found"));

        assertThatThrownBy(() -> application.update(writer, FEED_ID, updateRequest(null, OTHER_COLLECTION_ID),
                new FeedImageUpdateRequest(images)))
                .isInstanceOf(CustomCollectionException.class);

        thenFeedIsUnchanged(feed);
    }

    @DisplayName("컬렉션 소유자가 피드 작성자를 차단한 컬렉션으로 바꾸는 수정은 부작용 없이 거부한다")
    @Test
    void rejectsBlockedCollectionOnUpdateWithoutSideEffects() {
        Feed feed = givenOwnedFeed(NOVEL_ID, null);
        givenCollection(OTHER_COLLECTION_ID, OTHER_ID, true);
        givenBlocked(WRITER_ID, OTHER_ID);

        assertThatThrownBy(() -> application.update(writer, FEED_ID, updateRequest(null, OTHER_COLLECTION_ID),
                new FeedImageUpdateRequest(images)))
                .isInstanceOf(CustomBlockException.class);

        assertThat(feed.getCollectionId()).isNull();
        thenFeedIsUnchanged(feed);
    }

    @DisplayName("유효한 수정은 기존 이미지 삭제 이벤트를 발행한다")
    @Test
    void publishesOldImageDeleteEventOnValidUpdate() {
        givenOwnedFeed(null, null);
        givenCollection(COLLECTION_ID, OTHER_ID, true);

        application.update(writer, FEED_ID, updateRequest(null, COLLECTION_ID), new FeedImageUpdateRequest(null));

        ArgumentCaptor<FeedImageDeleteEvent> captor = ArgumentCaptor.forClass(FeedImageDeleteEvent.class);
        then(eventPublisher).should().publishEvent(captor.capture());
        assertThat(captor.getValue().imageUrls()).containsExactly("old.png");
    }

    private void thenNothingWasCreated() {
        then(feedImageService).should(never()).processFeedImages(any());
        then(feedService).should(never()).createFeed(any());
    }

    private void thenFeedIsUnchanged(Feed feed) {
        assertThat(feed.getFeedContent()).isEqualTo("old content");
        assertThat(feed.getNovelId()).isEqualTo(NOVEL_ID);
        assertThat(feed.getImages()).extracting(FeedImage::getUrl).containsExactly("old.png");
        then(feedImageService).should(never()).processFeedImages(any());
        then(eventPublisher).should(never()).publishEvent(any());
    }

    private Feed savedFeed() {
        ArgumentCaptor<Feed> captor = ArgumentCaptor.forClass(Feed.class);
        then(feedService).should().createFeed(captor.capture());
        return captor.getValue();
    }

    private Feed givenOwnedFeed(Long novelId, Long collectionId) {
        Feed feed = Feed.create("old content", novelId, collectionId, false, true, writer,
                new ArrayList<>(List.of(FeedImage.createThumbnail("old.png"))));
        given(feedService.getOwnedFeedOrException(FEED_ID, WRITER_ID)).willReturn(feed);
        return feed;
    }

    private void givenCollection(long collectionId, long ownerId, boolean isPublic) {
        given(collectionService.getCollectionAccessOrException(collectionId))
                .willReturn(new CollectionAccess(collectionId, ownerId, isPublic));
    }

    private void givenBlocked(long userId, long targetUserId) {
        willThrow(new CustomBlockException(BLOCKED_USER_ACCESS, "blocked"))
                .given(blockService).validateNotBlocked(userId, targetUserId);
    }

    private FeedCreateRequest createRequest(Long novelId, Long collectionId) {
        return new FeedCreateRequest("content", novelId, collectionId, false, true);
    }

    private FeedUpdateRequest updateRequest(Long novelId, Long collectionId) {
        return new FeedUpdateRequest("new content", novelId, collectionId, false, true);
    }

    private User user(long userId) {
        User user = mock(User.class);
        given(user.getUserId()).willReturn(userId);
        return user;
    }
}
