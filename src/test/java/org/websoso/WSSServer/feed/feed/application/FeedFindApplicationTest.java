package org.websoso.WSSServer.feed.feed.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.websoso.WSSServer.user.exception.CustomBlockError.BLOCKED_USER_ACCESS;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.websoso.WSSServer.collection.controller.dto.CollectionNovelSummaryGetResponse;
import org.websoso.WSSServer.collection.service.CollectionQueryService;
import org.websoso.WSSServer.feed.comment.service.CommentQueryService;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionDetailResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedGetResponse;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.repository.projection.FeedCollectionRow;
import org.websoso.WSSServer.feed.feed.service.FeedLikeService;
import org.websoso.WSSServer.feed.feed.service.FeedQueryService;
import org.websoso.WSSServer.feed.feed.service.FeedServiceImpl;
import org.websoso.WSSServer.novel.service.GenreServiceImpl;
import org.websoso.WSSServer.novel.service.NovelServiceImpl;
import org.websoso.WSSServer.user.domain.AvatarProfile;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.exception.CustomBlockException;
import org.websoso.WSSServer.user.service.AvatarService;
import org.websoso.WSSServer.user.service.BlockService;
import org.websoso.WSSServer.user.service.UserService;

/**
 * 피드 상세가 연결 컬렉션을 조회 시점 상태로 함께 돌려주면서 기존 피드 접근 정책을 유지하는지 확인한다.
 */
@ExtendWith(MockitoExtension.class)
class FeedFindApplicationTest {

    private static final long VIEWER_ID = 1L;
    private static final long WRITER_ID = 2L;
    private static final long FEED_ID = 10L;
    private static final long COLLECTION_ID = 30L;

    @InjectMocks
    private FeedFindApplication application;

    @Mock
    private GenreServiceImpl genreService;

    @Mock
    private UserService userService;

    @Mock
    private FeedServiceImpl feedServiceImpl;

    @Mock
    private FeedQueryService feedQueryService;

    @Mock
    private NovelServiceImpl novelServiceImpl;

    @Mock
    private AvatarService avatarService;

    @Mock
    private FeedLikeService feedLikeService;

    @Mock
    private BlockService blockService;

    @Mock
    private CommentQueryService commentQueryService;

    @Mock
    private CollectionQueryService collectionQueryService;

    private final User viewer = user(VIEWER_ID);

    @DisplayName("상세는 사용 가능한 연결 컬렉션의 제목·설명·작품 수와 미리보기 작품 이미지를 작품 정보와 함께 돌려준다")
    @Test
    void returnsAvailableCollectionWithFeed() {
        Feed feed = givenAccessibleFeed(COLLECTION_ID);
        givenCollectionRow(feed, row(true));
        given(collectionQueryService.findRecentNovelPreviews(List.of(COLLECTION_ID), 5))
                .willReturn(Map.of(COLLECTION_ID, List.of(preview(1L), preview(2L))));

        FeedGetResponse response = application.getFeedById(viewer, FEED_ID);

        assertThat(response.collection()).isEqualTo(FeedCollectionDetailResponse.available(
                COLLECTION_ID, "collection", "description", 7,
                List.of("https://example.com/1.png", "https://example.com/2.png")));
        assertThat(response.feedContent()).isEqualTo("content");
    }

    @DisplayName("사용할 수 없는 컬렉션이 연결돼도 피드 본문은 그대로 돌려주고 컬렉션 값은 숨기며 작품 이미지를 읽지 않는다")
    @Test
    void returnsFeedWithUnavailableCollection() {
        Feed feed = givenAccessibleFeed(COLLECTION_ID);
        givenCollectionRow(feed, row(false));

        FeedGetResponse response = application.getFeedById(viewer, FEED_ID);

        assertThat(response.feedContent()).isEqualTo("content");
        assertThat(response.collection()).isEqualTo(FeedCollectionDetailResponse.unavailable());
        assertThat(response.collection().novelImages()).isNull();
        then(collectionQueryService).should(never()).findRecentNovelPreviews(any(), anyInt());
    }

    @DisplayName("컬렉션을 연결하지 않은 피드는 collection이 null이고 컬렉션을 조회하지 않는다")
    @Test
    void returnsNullCollectionWithoutLookup() {
        givenAccessibleFeed(null);

        FeedGetResponse response = application.getFeedById(viewer, FEED_ID);

        assertThat(response.collection()).isNull();
        then(feedQueryService).should(never()).findFeedCollectionRow(any(), any());
        then(collectionQueryService).should(never()).findRecentNovelPreviews(any(), anyInt());
    }

    @DisplayName("피드 작성자와 차단 관계면 기존처럼 피드 상세 자체를 거부한다")
    @Test
    void keepsFeedBlockPolicy() {
        User writer = user(WRITER_ID);
        Feed feed = Feed.create("content", null, COLLECTION_ID, false, true, writer, new ArrayList<>());
        given(feedServiceImpl.getAccessFeedOrException(FEED_ID, VIEWER_ID)).willReturn(feed);
        willThrow(new CustomBlockException(BLOCKED_USER_ACCESS, "blocked"))
                .given(blockService).validateNotBlocked(VIEWER_ID, WRITER_ID);

        assertThatThrownBy(() -> application.getFeedById(viewer, FEED_ID))
                .isInstanceOf(CustomBlockException.class);
        then(feedQueryService).should(never()).findFeedCollectionRow(any(), any());
    }

    private Feed givenAccessibleFeed(Long collectionId) {
        User writer = user(WRITER_ID);
        given(writer.getAvatarProfileId()).willReturn(1L);
        Feed feed = Feed.create("content", null, collectionId, false, true, writer, new ArrayList<>());
        given(feedServiceImpl.getAccessFeedOrException(FEED_ID, VIEWER_ID)).willReturn(feed);
        given(avatarService.getAvatarProfileOrException(1L)).willReturn(mock(AvatarProfile.class));
        given(novelServiceImpl.findOptionalNovel(null)).willReturn(Optional.empty());
        given(blockService.findBlockRelationUserIds(VIEWER_ID)).willReturn(List.of());
        return feed;
    }

    private void givenCollectionRow(Feed feed, FeedCollectionRow row) {
        given(feedQueryService.findFeedCollectionRow(feed, VIEWER_ID)).willReturn(Optional.of(row));
    }

    private FeedCollectionRow row(boolean isPublic) {
        return new FeedCollectionRow(FEED_ID, COLLECTION_ID, "collection", "description", isPublic, 7L, false, false);
    }

    private CollectionNovelSummaryGetResponse preview(long novelId) {
        return new CollectionNovelSummaryGetResponse(novelId, "title", "https://example.com/" + novelId + ".png", "author");
    }

    private User user(long userId) {
        User user = mock(User.class);
        given(user.getUserId()).willReturn(userId);
        return user;
    }
}
