package org.websoso.WSSServer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.websoso.WSSServer.domain.common.ContentType.NOVEL;
import static org.websoso.WSSServer.domain.common.ContentType.WEBTOON;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.GenrePreference;
import org.websoso.WSSServer.dto.novel.NovelGetResponseBasic;
import org.websoso.WSSServer.dto.novel.NovelSummaryResponse;
import org.websoso.WSSServer.dto.novel.SearchedNovelsResponse;
import org.websoso.WSSServer.dto.userNovel.TasteNovelGetResponse;
import org.websoso.WSSServer.dto.userNovel.TasteNovelsGetResponse;
import org.websoso.WSSServer.feed.feed.repository.FeedRepository;
import org.websoso.WSSServer.library.service.AttractivePointService;
import org.websoso.WSSServer.library.service.KeywordService;
import org.websoso.WSSServer.library.service.LibraryService;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.domain.NovelGenre;
import org.websoso.WSSServer.novel.domain.NovelStatistics;
import org.websoso.WSSServer.novel.service.GenreServiceImpl;
import org.websoso.WSSServer.novel.service.KeywordServiceImpl;
import org.websoso.WSSServer.novel.service.NovelServiceImpl;
import org.websoso.WSSServer.novel.service.PopularNovelService;
import org.websoso.WSSServer.recentsearch.event.NovelSearchedEvent;
import org.websoso.WSSServer.repository.GenrePreferenceRepository;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.repository.AvatarProfileRepository;
import org.websoso.WSSServer.user.service.BlockService;

/**
 * 작품 검색 애플리케이션의 조회 조합 로직을 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class SearchNovelApplicationTest {

    @InjectMocks
    private SearchNovelApplication searchNovelApplication;

    @Mock
    private NovelServiceImpl novelService;

    @Mock
    private PopularNovelService popularNovelService;

    @Mock
    private GenreServiceImpl genreService;

    @Mock
    private AttractivePointService attractivePointService;

    @Mock
    private KeywordService libraryKeywordService;

    @Mock
    private KeywordServiceImpl keywordService;

    @Mock
    private LibraryService libraryService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private BlockService blockService;

    @Mock
    private FeedRepository feedRepository;

    @Mock
    private GenrePreferenceRepository genrePreferenceRepository;

    @Mock
    private AvatarProfileRepository avatarProfileRepository;

    @Mock
    private User user;

    @Mock
    private GenrePreference genrePreference;

    @Mock
    private Genre genre;

    @Mock
    private NovelGenre novelGenre;

    @Mock
    private Novel novel;

    @Mock
    private NovelStatistics novelStatistics;

    @DisplayName("작품 기본 정보의 평점 통계를 통계 데이터로 반환한다")
    @Test
    void getsNovelBasicInfoWithNovelStatistics() {
        given(novelService.getNovelWithStatisticsOrException(1L)).willReturn(novel);
        given(novelService.getGenresByNovel(novel)).willReturn(List.of(novelGenre));
        given(novelGenre.getGenre()).willReturn(genre);
        given(genre.getGenreName()).willReturn("fantasy");
        given(genre.getGenreImage()).willReturn("https://example.com/genre.png");
        given(novel.getNovelStatistics()).willReturn(novelStatistics);
        given(novelStatistics.getAverageRating()).willReturn(new BigDecimal("4.250"));
        given(novelStatistics.getRatingCount()).willReturn(8L);
        given(libraryService.getInterestCount(novel)).willReturn(3);
        given(feedRepository.countByNovelId(1L)).willReturn(5);

        NovelGetResponseBasic response = searchNovelApplication.getNovelInfoBasic(user, 1L);

        assertThat(response.novelRating()).isEqualTo(4.3f);
        assertThat(response.novelRatingCount()).isEqualTo(8);
        then(novelService).should().getNovelWithStatisticsOrException(1L);
    }

    @DisplayName("장르가 여러 개인 작품의 장르 아이콘은 무작위가 아닌 대표 장르(장르명 알파벳순 첫 장르)의 아이콘이다")
    @Test
    void getsRepresentativeGenreImageForMultipleGenres() {
        Genre daily = mock(Genre.class);
        Genre comedy = mock(Genre.class);
        NovelGenre dailyGenre = mock(NovelGenre.class);
        NovelGenre comedyGenre = mock(NovelGenre.class);
        given(dailyGenre.getGenre()).willReturn(daily);
        given(comedyGenre.getGenre()).willReturn(comedy);
        given(daily.getGenreName()).willReturn("daily");
        given(comedy.getGenreName()).willReturn("comedy");
        given(comedy.getGenreImage()).willReturn("https://example.com/comedy.png");
        given(novelService.getNovelWithStatisticsOrException(1L)).willReturn(novel);
        given(novelService.getGenresByNovel(novel)).willReturn(List.of(dailyGenre, comedyGenre));
        given(novel.getNovelStatistics()).willReturn(novelStatistics);
        given(novelStatistics.getAverageRating()).willReturn(new BigDecimal("4.250"));
        given(novelStatistics.getRatingCount()).willReturn(8L);

        NovelGetResponseBasic response = searchNovelApplication.getNovelInfoBasic(user, 1L);

        assertThat(response.novelGenres()).isEqualTo("일상/개그");
        assertThat(response.novelGenreImage()).isEqualTo("https://example.com/comedy.png");
    }

    // 추천 작품의 관심 수와 평점 통계를 컬렉션 로딩 없이 응답에 반영하는지 검증한다.
    @DisplayName("취향 추천 작품의 통계를 일괄 조회 결과로 반환한다")
    @Test
    void getsTasteNovelsWithAggregatedStatistics() {
        given(genrePreferenceRepository.findByUser(user)).willReturn(List.of(genrePreference));
        given(genrePreference.getGenre()).willReturn(genre);
        given(libraryService.getTasteNovels(List.of(genre), List.of(NOVEL))).willReturn(List.of(novel));
        given(novel.getNovelId()).willReturn(1L);
        given(novel.getTitle()).willReturn("작품명");
        given(novel.getAuthor()).willReturn("작가명");
        given(novel.getNovelImage()).willReturn("https://example.com/novel.png");
        given(novel.getContentType()).willReturn(NOVEL);
        given(novel.getNovelStatistics()).willReturn(novelStatistics);
        given(novelStatistics.getAverageRating()).willReturn(new BigDecimal("4.250"));
        given(novelStatistics.getRatingCount()).willReturn(8L);
        given(libraryService.getInterestCountsByNovelIds(List.of(1L))).willReturn(Map.of(1L, 3L));

        TasteNovelsGetResponse response = searchNovelApplication.getTasteNovels(user, null);

        assertThat(response.tasteNovels()).containsExactly(new TasteNovelGetResponse(
                1L,
                "작품명",
                "작가명",
                "https://example.com/novel.png",
                3L,
                4.25f,
                8L,
                NOVEL
        ));
        then(libraryService).should().getInterestCountsByNovelIds(List.of(1L));
        then(novel).should(never()).getUserNovels();
    }

    // 인기작을 먼저 고른 뒤 거르면 10개를 채우지 못하므로, 요청 유형으로 거른 ID에서만 고르는지 검증한다.
    @DisplayName("오늘의 발견은 요청한 작품 유형의 인기작 중에서만 고른다")
    @Test
    void picksTodayPopularNovelsOnlyFromRequestedContentTypes() {
        given(popularNovelService.getNovelIdsFromPopularNovel()).willReturn(List.of(1L, 2L, 3L));
        given(novelService.filterNovelIdsByContentTypes(List.of(1L, 2L, 3L), List.of(NOVEL)))
                .willReturn(new ArrayList<>(List.of(1L, 3L)));

        searchNovelApplication.getTodayPopularNovels(null, 2, null);

        then(novelService).should().getSelectedPopularNovels(argThat(ids -> ids.size() == 2
                && ids.containsAll(List.of(1L, 3L))));
    }

    /**
     * 최근 검색어 저장은 검색 결과와 별개의 부수 효과다. 검색 화면이 아닌 곳(작품 연결, 컬렉션 담기 등)에서
     * 같은 검색 API를 쓰면 사용자가 검색한 적 없는 단어가 최근 검색어로 남는다.
     * 요청이 저장을 원하는지(recordRecentSearch)를 기존 저장 조건과 함께 검증한다.
     */
    @Nested
    @DisplayName("작품 검색의 최근 검색어 저장")
    class SearchNovelsRecentSearch {

        private static final String QUERY = "재혼 황후";
        private static final String SANITIZED_QUERY = "재혼황후";
        private static final long USER_ID = 42L;

        @DisplayName("저장을 요청한 로그인 사용자의 검색은 정규화된 검색어로 저장 이벤트를 발행한다")
        @Test
        void publishesNovelSearchedEventWhenRecordRecentSearchIsTrue() {
            givenLoginUser();
            givenSearchResult();

            searchNovelApplication.searchNovels(user, QUERY, 0, 10, true, null);

            then(eventPublisher).should().publishEvent(new NovelSearchedEvent(USER_ID, SANITIZED_QUERY));
        }

        // 검색 결과가 없어도 사용자가 검색한 사실은 남아야 하므로 기존처럼 저장한다.
        @DisplayName("검색 결과가 없어도 저장을 요청하면 저장 이벤트를 발행한다")
        @Test
        void publishesNovelSearchedEventWhenNoNovelMatches() {
            givenLoginUser();
            givenEmptySearchResult();

            searchNovelApplication.searchNovels(user, QUERY, 0, 10, true, null);

            then(eventPublisher).should().publishEvent(new NovelSearchedEvent(USER_ID, SANITIZED_QUERY));
        }

        @DisplayName("저장을 요청하지 않은 검색은 로그인 사용자여도 저장 이벤트를 발행하지 않는다")
        @Test
        void doesNotPublishNovelSearchedEventWhenRecordRecentSearchIsFalse() {
            givenSearchResult();

            searchNovelApplication.searchNovels(user, QUERY, 0, 10, false, null);

            then(eventPublisher).should(never()).publishEvent(any());
        }

        // 저장 여부와 무관하게 검색 결과·전체 개수·다음 페이지 여부는 그대로여야 한다.
        @DisplayName("저장을 요청하지 않아도 검색 결과와 페이지 정보는 그대로 반환한다")
        @Test
        void returnsSameSearchResultWhenRecordRecentSearchIsFalse() {
            givenSearchResult();

            SearchedNovelsResponse response = searchNovelApplication.searchNovels(user, QUERY, 0, 10, false, null);

            assertThat(response.resultCount()).isEqualTo(1L);
            assertThat(response.isLoadable()).isFalse();
            assertThat(response.novels()).hasSize(1);
            assertThat(response.novels().get(0).novelId()).isEqualTo(1L);
        }

        @DisplayName("비로그인 검색은 저장을 요청해도 저장 이벤트를 발행하지 않는다")
        @Test
        void doesNotPublishNovelSearchedEventForAnonymousUser() {
            givenSearchResult();

            searchNovelApplication.searchNovels(null, QUERY, 0, 10, true, null);

            then(eventPublisher).should(never()).publishEvent(any());
        }

        @DisplayName("정규화 후 빈 검색어는 저장을 요청해도 저장 이벤트를 발행하지 않는다")
        @Test
        void doesNotPublishNovelSearchedEventForBlankQuery() {
            searchNovelApplication.searchNovels(user, "   !!!   ", 0, 10, true, null);

            then(eventPublisher).should(never()).publishEvent(any());
        }

        private void givenLoginUser() {
            given(user.getUserId()).willReturn(USER_ID);
        }

        private void givenSearchResult() {
            given(novel.getNovelId()).willReturn(1L);
            given(novel.getTitle()).willReturn("작품명");
            given(novel.getAuthor()).willReturn("작가명");
            given(novel.getNovelImage()).willReturn("https://example.com/novel.png");
            given(novel.getNovelStatistics()).willReturn(novelStatistics);
            given(novelStatistics.getAverageRating()).willReturn(new BigDecimal("4.250"));
            given(novelStatistics.getRatingCount()).willReturn(8L);
            given(libraryService.getInterestCountsByNovelIds(List.of(1L))).willReturn(Map.of(1L, 3L));
            givenSearchPage(new PageImpl<>(List.of(novel), PageRequest.of(0, 10), 1));
        }

        private void givenEmptySearchResult() {
            given(libraryService.getInterestCountsByNovelIds(List.of())).willReturn(Map.of());
            givenSearchPage(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));
        }

        // 기존 앱은 작품 유형을 보내지 않으므로 소설만 검색해야 한다.
        private void givenSearchPage(Page<Novel> page) {
            given(novelService.searchNovels(PageRequest.of(0, 10), SANITIZED_QUERY, List.of(NOVEL))).willReturn(page);
        }
    }

    @DisplayName("웹툰을 요청하면 요청한 작품 유형으로 검색하고 결과에 작품 유형을 담는다")
    @Test
    void searchesRequestedContentTypes() {
        given(novel.getNovelId()).willReturn(1L);
        given(novel.getContentType()).willReturn(WEBTOON);
        given(libraryService.getInterestCountsByNovelIds(List.of(1L))).willReturn(Map.of());
        given(novelService.searchNovels(PageRequest.of(0, 10), "재혼황후", List.of(NOVEL, WEBTOON)))
                .willReturn(new PageImpl<>(List.of(novel), PageRequest.of(0, 10), 1));

        SearchedNovelsResponse response = searchNovelApplication.searchNovels(
                null, "재혼 황후", 0, 10, false, List.of(NOVEL, WEBTOON, NOVEL));

        assertThat(response.novels()).extracting(NovelSummaryResponse::contentType).containsExactly(WEBTOON);
    }
}
