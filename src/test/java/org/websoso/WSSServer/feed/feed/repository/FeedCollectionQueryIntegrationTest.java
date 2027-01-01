package org.websoso.WSSServer.feed.feed.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import jakarta.persistence.EntityManager;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.util.ReflectionTestUtils;
import org.websoso.WSSServer.collection.domain.Collection;
import org.websoso.WSSServer.collection.repository.CollectionQueryRepositoryImpl;
import org.websoso.WSSServer.collection.service.CollectionQueryService;
import org.websoso.WSSServer.config.JpaAuditingConfig;
import org.websoso.WSSServer.config.QueryDslConfig;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionDetailResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionSummaryResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedGetResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedInfo;
import org.websoso.WSSServer.feed.feed.controller.dto.UserFeedGetResponse;
import org.websoso.WSSServer.feed.comment.service.CommentQueryService;
import org.websoso.WSSServer.feed.feed.application.FeedFindApplication;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.repository.projection.FeedCollectionRow;
import org.websoso.WSSServer.feed.feed.service.FeedLikeService;
import org.websoso.WSSServer.feed.feed.service.FeedQueryService;
import org.websoso.WSSServer.feed.feed.service.FeedServiceImpl;
import org.websoso.WSSServer.novel.service.GenreServiceImpl;
import org.websoso.WSSServer.novel.service.NovelServiceImpl;
import org.websoso.WSSServer.user.domain.AvatarProfile;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.domain.NovelGenre;
import org.websoso.WSSServer.user.domain.Block;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.AvatarService;
import org.websoso.WSSServer.user.service.BlockService;
import org.websoso.WSSServer.user.service.UserService;

/**
 * 피드에 연결한 컬렉션의 사용 가능 여부를 실제 JPA/QueryDSL 쿼리로 확인한다.
 * 외부 DB 없이 H2(MySQL 모드)로 엔티티 스키마를 만들고, 페이지 단위 조회가 피드 수에 비례해 쿼리를 늘리지 않는지
 * Hibernate 통계의 실행 쿼리 수로 확인한다.
 */
@DataJpaTest(showSql = false, properties = {
        "spring.config.location=classpath:/application-popular-novel-test.properties",
        "spring.datasource.url=jdbc:h2:mem:feed-collection;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=USER",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "decorator.datasource.enabled=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = FeedCollectionQueryIntegrationTest.JpaTestConfig.class)
class FeedCollectionQueryIntegrationTest {

    @Autowired
    private FeedCollectionQueryRepository feedCollectionQueryRepository;

    @Autowired
    private FeedQueryService feedQueryService;

    @Autowired
    private FeedCustomRepositoryImpl feedCustomRepository;

    @Autowired
    private CollectionQueryService collectionQueryService;

    @Autowired
    private EntityManager entityManager;

    private User writer;
    private User owner;
    private User viewer;
    private Novel novel;

    @BeforeEach
    void setUp() {
        writer = saveUser("writer");
        owner = saveUser("owner");
        viewer = saveUser("viewer");
        novel = saveNovel("novel");
    }

    @DisplayName("공개 컬렉션은 제목·설명·작품 수를 함께 읽는다")
    @Test
    void readsAvailableCollection() {
        Novel second = saveNovel("second");
        Collection collection = saveCollection(owner, true, novel, second);
        Feed feed = saveFeed(writer, null, collection.getCollectionId());
        flushAndClear();

        FeedCollectionRow row = findRow(feed, viewer.getUserId());

        assertThat(row.isAvailable()).isTrue();
        FeedCollectionDetailResponse detail = row.toDetail(List.of());
        assertThat(detail.isAvailable()).isTrue();
        assertThat(detail.collectionId()).isEqualTo(collection.getCollectionId());
        assertThat(detail.collectionName()).isEqualTo("collection");
        assertThat(detail.collectionDescription()).isEqualTo("description");
        assertThat(detail.novelCount()).isEqualTo(2);
    }

    @DisplayName("컬렉션을 연결하지 않은 피드는 결과에 없다")
    @Test
    void skipsFeedWithoutCollection() {
        Feed feed = saveFeed(writer, novel.getNovelId(), null);
        flushAndClear();

        assertThat(feedCollectionQueryRepository.findFeedCollectionRows(List.of(feed.getFeedId()), null)).isEmpty();
    }

    @DisplayName("빈 페이지는 쿼리를 실행하지 않는다")
    @Test
    void emptyPageRunsNoQuery() {
        Statistics statistics = statistics();

        assertThat(feedCollectionQueryRepository.findFeedCollectionRows(List.of(), viewer.getUserId())).isEmpty();
        assertThat(statistics.getPrepareStatementCount()).isZero();
    }

    @DisplayName("삭제된 컬렉션을 연결한 피드는 남고 사용 불가로 읽는다")
    @Test
    void deletedCollectionIsUnavailable() {
        Collection collection = saveCollection(owner, true, novel);
        Feed feed = saveFeed(writer, novel.getNovelId(), collection.getCollectionId());
        flushAndClear();

        entityManager.remove(entityManager.find(Collection.class, collection.getCollectionId()));
        flushAndClear();

        Feed remaining = entityManager.find(Feed.class, feed.getFeedId());
        assertThat(remaining).isNotNull();
        assertThat(remaining.getFeedContent()).isEqualTo("content");
        assertThat(remaining.getNovelId()).isEqualTo(novel.getNovelId());
        assertThat(remaining.getCollectionId()).isEqualTo(collection.getCollectionId());

        FeedCollectionRow row = findRow(feed, viewer.getUserId());
        assertThat(row.isAvailable()).isFalse();
        assertUnavailable(row);
    }

    @DisplayName("비공개로 바뀐 컬렉션은 소유자가 보더라도 사용 불가로 읽는다")
    @Test
    void privateCollectionIsUnavailableEvenForOwner() {
        Collection collection = saveCollection(owner, false, novel);
        Feed feed = saveFeed(owner, null, collection.getCollectionId());
        flushAndClear();

        assertUnavailable(findRow(feed, owner.getUserId()));
        assertUnavailable(findRow(feed, null));
    }

    @DisplayName("피드 작성자가 컬렉션 소유자를 차단하면 비로그인 조회에도 사용 불가다")
    @Test
    void writerBlockingOwnerIsUnavailable() {
        Feed feed = saveFeed(writer, null, saveCollection(owner, true, novel).getCollectionId());
        saveBlock(writer, owner);
        flushAndClear();

        assertUnavailable(findRow(feed, null));
        assertUnavailable(findRow(feed, viewer.getUserId()));
    }

    @DisplayName("컬렉션 소유자가 피드 작성자를 차단해도 사용 불가다")
    @Test
    void ownerBlockingWriterIsUnavailable() {
        Feed feed = saveFeed(writer, null, saveCollection(owner, true, novel).getCollectionId());
        saveBlock(owner, writer);
        flushAndClear();

        assertUnavailable(findRow(feed, null));
    }

    @DisplayName("조회자가 컬렉션 소유자를 차단하면 그 조회자에게만 사용 불가다")
    @Test
    void viewerBlockingOwnerIsUnavailableOnlyForViewer() {
        Feed feed = saveFeed(writer, null, saveCollection(owner, true, novel).getCollectionId());
        saveBlock(viewer, owner);
        flushAndClear();

        assertUnavailable(findRow(feed, viewer.getUserId()));
        assertThat(findRow(feed, writer.getUserId()).isAvailable()).isTrue();
        assertThat(findRow(feed, null).isAvailable()).isTrue();
    }

    @DisplayName("컬렉션 소유자가 조회자를 차단해도 그 조회자에게 사용 불가다")
    @Test
    void ownerBlockingViewerIsUnavailableForViewer() {
        Feed feed = saveFeed(writer, null, saveCollection(owner, true, novel).getCollectionId());
        saveBlock(owner, viewer);
        flushAndClear();

        assertUnavailable(findRow(feed, viewer.getUserId()));
    }

    @DisplayName("같은 컬렉션을 연결한 피드라도 작성자별로 차단 여부를 따로 판단한다")
    @Test
    void sameCollectionIsJudgedPerFeedWriter() {
        User blockedWriter = saveUser("blocked");
        Collection collection = saveCollection(owner, true, novel);
        Feed availableFeed = saveFeed(writer, null, collection.getCollectionId());
        Feed blockedFeed = saveFeed(blockedWriter, null, collection.getCollectionId());
        Feed duplicateFeed = saveFeed(writer, novel.getNovelId(), collection.getCollectionId());
        saveBlock(owner, blockedWriter);
        flushAndClear();

        Map<Long, FeedCollectionRow> rows = feedCollectionQueryRepository.findFeedCollectionRows(
                        List.of(availableFeed.getFeedId(), blockedFeed.getFeedId(), duplicateFeed.getFeedId()),
                        viewer.getUserId()).stream()
                .collect(Collectors.toMap(FeedCollectionRow::feedId, Function.identity()));

        assertThat(rows).hasSize(3);
        assertThat(rows.get(availableFeed.getFeedId()).isAvailable()).isTrue();
        assertThat(rows.get(duplicateFeed.getFeedId()).isAvailable()).isTrue();
        assertThat(rows.get(blockedFeed.getFeedId()).isAvailable()).isFalse();
    }

    @DisplayName("소소피드 목록은 피드 수와 관계없이 같은 수의 쿼리로 연결 컬렉션까지 읽는다")
    @Test
    void feedListQueryCountDoesNotGrowWithFeeds() {
        List<Feed> oneFeed = saveLinkedFeeds(1);
        List<Feed> manyFeeds = saveLinkedFeeds(6);
        flushAndClear();

        long oneFeedQueries = countQueries(() -> feedQueryService.findFeedInfoRows(oneFeed, viewer.getUserId()));
        long manyFeedQueries = countQueries(() -> feedQueryService.findFeedInfoRows(manyFeeds, viewer.getUserId()));

        assertThat(manyFeedQueries).isEqualTo(oneFeedQueries).isEqualTo(2);
    }

    @DisplayName("내 피드 목록은 피드 수와 관계없이 같은 수의 쿼리로 연결 컬렉션까지 읽는다")
    @Test
    void userFeedListQueryCountDoesNotGrowWithFeeds() {
        List<Feed> oneFeed = saveLinkedFeeds(1);
        List<Feed> manyFeeds = saveLinkedFeeds(6);
        flushAndClear();

        long oneFeedQueries = countQueries(() -> feedQueryService.findUserFeedRows(oneFeed, viewer.getUserId()));
        long manyFeedQueries = countQueries(() -> feedQueryService.findUserFeedRows(manyFeeds, viewer.getUserId()));

        assertThat(manyFeedQueries).isEqualTo(oneFeedQueries).isEqualTo(2);
    }

    @DisplayName("컬렉션을 연결한 피드가 없는 페이지는 연결 컬렉션 쿼리를 실행하지 않는다")
    @Test
    void pageWithoutLinkedFeedsRunsNoCollectionQuery() {
        List<Feed> feeds = List.of(saveFeed(writer, novel.getNovelId(), null), saveFeed(writer, null, null));
        flushAndClear();

        long queries = countQueries(() -> feedQueryService.findFeedInfoRows(feeds, viewer.getUserId()));

        assertThat(queries).isEqualTo(1);
    }

    @DisplayName("목록 응답은 미연결·사용 가능·사용 불가를 구분하고 작품 필드를 유지한다")
    @Test
    void feedListDistinguishesCollectionStates() {
        Collection available = saveCollection(owner, true, novel);
        Collection hidden = saveCollection(owner, false, novel);
        Feed notLinked = saveFeed(writer, novel.getNovelId(), null);
        Feed both = saveFeed(writer, novel.getNovelId(), available.getCollectionId());
        Feed unavailable = saveFeed(writer, null, hidden.getCollectionId());
        flushAndClear();

        Map<Long, FeedInfo> infos = feedQueryService.findFeedInfoRows(List.of(notLinked, both, unavailable), null)
                .stream()
                .collect(Collectors.toMap(FeedInfo::feedId, Function.identity()));

        assertThat(infos.get(notLinked.getFeedId()).collection()).isNull();
        assertThat(infos.get(both.getFeedId()).novelId()).isEqualTo(novel.getNovelId());
        assertThat(infos.get(both.getFeedId()).title()).isEqualTo("novel");
        assertThat(infos.get(both.getFeedId()).collection())
                .isEqualTo(FeedCollectionSummaryResponse.available(available.getCollectionId(), "collection", 1));
        assertThat(infos.get(unavailable.getFeedId()).collection())
                .isEqualTo(FeedCollectionSummaryResponse.unavailable());

        Map<Long, UserFeedGetResponse> userFeeds = feedQueryService
                .findUserFeedRows(List.of(notLinked, both, unavailable), writer.getUserId()).stream()
                .collect(Collectors.toMap(UserFeedGetResponse::feedId, Function.identity()));

        assertThat(userFeeds.get(notLinked.getFeedId()).collection()).isNull();
        assertThat(userFeeds.get(both.getFeedId()).collection().collectionId())
                .isEqualTo(available.getCollectionId());
        assertThat(userFeeds.get(unavailable.getFeedId()).collection())
                .isEqualTo(FeedCollectionSummaryResponse.unavailable());
    }

    @DisplayName("상세는 연결하지 않은 피드를 조회 없이 비워 둔다")
    @Test
    void detailWithoutCollectionRunsNoQuery() {
        Feed feed = saveFeed(writer, null, null);
        flushAndClear();

        long queries = countQueries(() -> assertThat(feedQueryService.findFeedCollectionRow(feed, null)).isEmpty());

        assertThat(queries).isZero();
    }

    @DisplayName("상세는 작품이 6개 이상이면 표시 순서 앞의 정확히 5개 이미지를 주고 대표 작품 위치를 바꾸지 않는다")
    @Test
    void detailReturnsFirstFiveNovelImagesInDisplayOrder() {
        List<Novel> novels = saveNovels("n1", "n2", "n3", "n4", "n5", "n6", "n7");
        Collection collection = saveCollection(owner, true, novels, novels.get(6).getNovelId());
        Feed feed = saveFeed(writer, null, collection.getCollectionId());
        flushAndClear();

        FeedCollectionDetailResponse detail = feedDetail(feed, viewer).collection();

        assertThat(detail.isAvailable()).isTrue();
        assertThat(detail.novelCount()).isEqualTo(7);
        assertThat(detail.novelImages()).containsExactly(
                imageOf("n1"), imageOf("n2"), imageOf("n3"), imageOf("n4"), imageOf("n5"));
    }

    @DisplayName("상세는 작품이 5개보다 적으면 실제 개수만 표시 순서대로 주고 대표 작품을 앞으로 옮기지 않는다")
    @Test
    void detailReturnsAllNovelImagesWhenFewerThanFive() {
        List<Novel> novels = saveNovels("a", "b", "c");
        Collection collection = saveCollection(owner, true, novels, novels.get(1).getNovelId());
        Feed feed = saveFeed(writer, null, collection.getCollectionId());
        flushAndClear();

        FeedCollectionDetailResponse detail = feedDetail(feed, viewer).collection();

        assertThat(detail.novelCount()).isEqualTo(3);
        assertThat(detail.novelImages()).containsExactly(imageOf("a"), imageOf("b"), imageOf("c"));
    }

    @DisplayName("상세는 사용 가능할 때만 미리보기 조회를 한 번 더 하고, 사용 불가면 이미지 없이 미리보기를 조회하지 않는다")
    @Test
    void detailReadsNovelImagesOnlyWhenAvailable() {
        List<Novel> novels = saveNovels("p1", "p2", "p3", "p4", "p5", "p6");
        Feed availableFeed = saveFeed(writer, null,
                saveCollection(owner, true, novels, novels.get(0).getNovelId()).getCollectionId());
        Feed unavailableFeed = saveFeed(writer, null,
                saveCollection(owner, false, novels, novels.get(0).getNovelId()).getCollectionId());
        Feed unlinkedFeed = saveFeed(writer, null, null);
        flushAndClear();

        long availableQueries = countQueries(() -> feedDetail(availableFeed, viewer));
        long unavailableQueries = countQueries(() -> {
            FeedCollectionDetailResponse detail = feedDetail(unavailableFeed, viewer).collection();
            assertThat(detail).isEqualTo(FeedCollectionDetailResponse.unavailable());
            assertThat(detail.novelImages()).isNull();
        });
        long unlinkedQueries = countQueries(() -> assertThat(feedDetail(unlinkedFeed, viewer).collection()).isNull());

        assertThat(availableQueries).isEqualTo(unavailableQueries + 1);
        assertThat(unlinkedQueries).isEqualTo(unavailableQueries - 1);
    }

    @DisplayName("내 피드의 그 외 필터는 컬렉션만 연결한 피드를 포함하고 작품 연결 피드는 제외한다")
    @Test
    void etcFilterIncludesCollectionOnlyFeeds() {
        Collection collection = saveCollection(owner, true, novel);
        Feed collectionOnly = saveFeed(writer, null, collection.getCollectionId());
        Feed nothing = saveFeed(writer, null, null);
        saveFeed(writer, novel.getNovelId(), collection.getCollectionId());
        saveFeed(writer, novel.getNovelId(), null);
        flushAndClear();

        User reloadedWriter = entityManager.find(User.class, writer.getUserId());
        List<Long> feedIds = feedCustomRepository.findFeedsByNoOffsetPagination(reloadedWriter, 0L, 10, null, null,
                        null, List.of(), writer.getUserId(), true).getContent().stream()
                .map(Feed::getFeedId)
                .toList();

        assertThat(feedIds).containsExactlyInAnyOrder(collectionOnly.getFeedId(), nothing.getFeedId());
        assertThat(feedCustomRepository.countVisibleFeeds(reloadedWriter, null, null, List.of(), writer.getUserId(),
                true)).isEqualTo(2L);
    }

    @DisplayName("홈 추천글 후보에서 컬렉션만 연결한 피드는 빠지고 작품도 연결한 피드는 작품 기준으로 남는다")
    @Test
    void popularCandidatesExcludeCollectionOnlyFeeds() {
        Genre genre = saveGenre("romance");
        saveNovelGenre(novel, genre);
        Collection collection = saveCollection(owner, true, novel);
        Feed novelOnly = saveFeed(writer, novel.getNovelId(), null);
        Feed both = saveFeed(writer, novel.getNovelId(), collection.getCollectionId());
        saveFeed(writer, null, collection.getCollectionId());
        flushAndClear();

        List<Long> feedIds = feedCustomRepository.findPopularRecommendedFeeds(null, 20,
                        List.of(entityManager.find(Genre.class, genre.getGenreId())), List.of()).stream()
                .map(Feed::getFeedId)
                .toList();

        assertThat(feedIds).containsExactlyInAnyOrder(novelOnly.getFeedId(), both.getFeedId());
    }

    @DisplayName("소소피드 전체 목록은 컬렉션 연결 여부와 관계없이 피드를 그대로 읽는다")
    @Test
    void feedListKeepsAllFeeds() {
        Collection collection = saveCollection(owner, false, novel);
        Feed linked = saveFeed(writer, null, collection.getCollectionId());
        Feed plain = saveFeed(writer, null, null);
        flushAndClear();

        List<Long> feedIds = feedCustomRepository.findFeeds(0L, null, PageRequest.of(0, 10), List.of())
                .getContent().stream()
                .map(Feed::getFeedId)
                .toList();

        assertThat(feedIds).contains(linked.getFeedId(), plain.getFeedId());
    }

    @DisplayName("장르가 여러 개인 작품은 피드 목록 쿼리와 작품 엔티티가 같은 대표 장르(장르명 알파벳순 첫 장르)를 쓴다")
    @Test
    void feedListAndNovelUseSameRepresentativeGenre() {
        saveNovelGenre(novel, saveGenre("daily"));
        saveNovelGenre(novel, saveGenre("comedy"));
        Feed feed = saveFeed(writer, novel.getNovelId(), null);
        flushAndClear();

        FeedInfo info = feedQueryService.findFeedInfoRows(List.of(feed), null).get(0);
        Novel loaded = entityManager.find(Novel.class, novel.getNovelId());

        assertThat(info.genreName()).isEqualTo("comedy");
        assertThat(loaded.getFirstGenreName()).isEqualTo(info.genreName());
    }

    private List<Feed> saveLinkedFeeds(int count) {
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> saveFeed(writer, novel.getNovelId(),
                        saveCollection(saveUser("owner-" + count + "-" + i), true, novel).getCollectionId()))
                .toList();
    }

    /**
     * 피드 상세 유스케이스를 실제 피드·컬렉션 조회 서비스로 실행한다. 컬렉션과 무관한 협력 객체만 대역으로 둔다.
     * 대역인 작품 조회는 빈 {@code Optional}을 돌려주므로 작품 미연결 피드로 처리된다.
     */
    private FeedGetResponse feedDetail(Feed feed, User detailViewer) {
        FeedServiceImpl feedService = mock(FeedServiceImpl.class);
        AvatarService avatarService = mock(AvatarService.class);
        given(feedService.getAccessFeedOrException(feed.getFeedId(), detailViewer.getUserId()))
                .willReturn(entityManager.find(Feed.class, feed.getFeedId()));
        given(avatarService.getAvatarProfileOrException(any())).willReturn(mock(AvatarProfile.class));

        FeedFindApplication application = new FeedFindApplication(mock(GenreServiceImpl.class),
                mock(UserService.class), feedService, feedQueryService, mock(NovelServiceImpl.class), avatarService,
                mock(FeedLikeService.class), mock(BlockService.class), mock(CommentQueryService.class),
                collectionQueryService);

        return application.getFeedById(detailViewer, feed.getFeedId());
    }

    private List<Novel> saveNovels(String... titles) {
        return Arrays.stream(titles).map(this::saveNovel).toList();
    }

    private String imageOf(String title) {
        return "https://example.com/" + title + ".png";
    }

    private FeedCollectionRow findRow(Feed feed, Long viewerId) {
        List<FeedCollectionRow> rows = feedCollectionQueryRepository.findFeedCollectionRows(
                List.of(feed.getFeedId()), viewerId);
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private void assertUnavailable(FeedCollectionRow row) {
        assertThat(row.isAvailable()).isFalse();
        assertThat(row.toSummary()).isEqualTo(FeedCollectionSummaryResponse.unavailable());
        assertThat(row.toDetail(List.of("https://example.com/leak.png")))
                .isEqualTo(FeedCollectionDetailResponse.unavailable());
    }

    private long countQueries(Runnable runnable) {
        Statistics statistics = statistics();
        runnable.run();
        long count = statistics.getPrepareStatementCount();
        entityManager.clear();
        return count;
    }

    private Statistics statistics() {
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        return statistics;
    }

    private User saveUser(String nickname) {
        User user = User.createBySocial("social-" + nickname, nickname, nickname + "@example.com");
        entityManager.persist(user);
        return user;
    }

    private Novel saveNovel(String title) {
        Novel saved = BeanUtils.instantiateClass(Novel.class);
        ReflectionTestUtils.setField(saved, "title", title);
        ReflectionTestUtils.setField(saved, "author", "author");
        ReflectionTestUtils.setField(saved, "novelImage", "https://example.com/" + title + ".png");
        ReflectionTestUtils.setField(saved, "novelDescription", "description");
        ReflectionTestUtils.setField(saved, "isCompleted", false);
        entityManager.persist(saved);
        return saved;
    }

    private Genre saveGenre(String name) {
        Genre genre = BeanUtils.instantiateClass(Genre.class);
        ReflectionTestUtils.setField(genre, "genreName", name);
        ReflectionTestUtils.setField(genre, "genreImage", "https://example.com/genre.png");
        entityManager.persist(genre);
        return genre;
    }

    private void saveNovelGenre(Novel target, Genre genre) {
        NovelGenre novelGenre = BeanUtils.instantiateClass(NovelGenre.class);
        ReflectionTestUtils.setField(novelGenre, "novel", target);
        ReflectionTestUtils.setField(novelGenre, "genre", genre);
        entityManager.persist(novelGenre);
    }

    private Collection saveCollection(User collectionOwner, boolean isPublic, List<Novel> novels,
                                      Long representativeNovelId) {
        Collection collection = Collection.create(collectionOwner, "collection", "description", isPublic,
                novels, representativeNovelId);
        entityManager.persist(collection);
        return collection;
    }

    private Collection saveCollection(User collectionOwner, boolean isPublic, Novel... novels) {
        Collection collection = Collection.create(collectionOwner, "collection", "description", isPublic,
                List.of(novels), novels[0].getNovelId());
        entityManager.persist(collection);
        return collection;
    }

    private Feed saveFeed(User feedWriter, Long novelId, Long collectionId) {
        Feed feed = Feed.create("content", novelId, collectionId, false, true, feedWriter, new java.util.ArrayList<>());
        entityManager.persist(feed);
        return feed;
    }

    private void saveBlock(User blocking, User blocked) {
        entityManager.persist(Block.create(blocking.getUserId(), blocked.getUserId()));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    // Redis와 외부 연동 없이 피드 조회에 필요한 JPA/QueryDSL 경로만 구성한다.
    // Repository 자동 스캔이 전체 패키지를 훑지 않도록 피드 패키지의 Repository 하나만 등록한다.
    @TestComponent
    @Configuration(proxyBeanMethods = false)
    @EntityScan("org.websoso.WSSServer")
    @EnableJpaRepositories(basePackageClasses = PopularFeedRepository.class, includeFilters = @Filter(
            type = FilterType.ASSIGNABLE_TYPE, classes = PopularFeedRepository.class))
    @Import({FeedQueryService.class, FeedQueryRepositoryImpl.class, FeedCollectionQueryRepositoryImpl.class,
            FeedCustomRepositoryImpl.class, CollectionQueryService.class, CollectionQueryRepositoryImpl.class,
            JpaAuditingConfig.class, QueryDslConfig.class})
    static class JpaTestConfig {
    }
}
