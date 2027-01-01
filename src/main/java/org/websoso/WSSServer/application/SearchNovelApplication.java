package org.websoso.WSSServer.application;

import static org.websoso.WSSServer.exception.error.CustomGenreError.GENRE_NOT_FOUND;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.websoso.WSSServer.dto.novel.AutocompleteKeywordsResponse;
import org.websoso.WSSServer.library.domain.UserNovelKeyword;
import org.websoso.WSSServer.recentsearch.event.NovelSearchedEvent;
import org.websoso.WSSServer.user.domain.AvatarProfile;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.GenrePreference;
import org.websoso.WSSServer.dto.novel.FilteredNovelsResponse;
import org.websoso.WSSServer.dto.novel.NovelSummaryResponse;
import org.websoso.WSSServer.dto.novel.SearchedNovelsResponse;
import org.websoso.WSSServer.library.service.AttractivePointService;
import org.websoso.WSSServer.library.service.KeywordService;
import org.websoso.WSSServer.user.repository.AvatarProfileRepository;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.domain.common.GenreName;
import org.websoso.WSSServer.dto.novel.NovelGetResponseBasic;
import org.websoso.WSSServer.dto.novel.NovelGetResponseInfoTab;
import org.websoso.WSSServer.dto.popularNovel.PopularNovelsGetResponse;
import org.websoso.WSSServer.dto.userNovel.TasteNovelGetResponse;
import org.websoso.WSSServer.dto.userNovel.TasteNovelsGetResponse;
import org.websoso.WSSServer.exception.exception.CustomGenreException;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.feed.feed.repository.FeedRepository;
import org.websoso.WSSServer.library.domain.Keyword;
import org.websoso.WSSServer.library.service.LibraryService;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.domain.NovelGenre;
import org.websoso.WSSServer.novel.service.GenreServiceImpl;
import org.websoso.WSSServer.novel.service.KeywordServiceImpl;
import org.websoso.WSSServer.novel.service.NovelServiceImpl;
import org.websoso.WSSServer.novel.service.PopularNovelService;
import org.websoso.WSSServer.repository.GenrePreferenceRepository;
import org.websoso.WSSServer.user.service.BlockService;

@Service
@RequiredArgsConstructor
public class SearchNovelApplication {

    private final NovelServiceImpl novelService;
    private final PopularNovelService popularNovelService;
    private final GenreServiceImpl genreService;
    private final AttractivePointService libraryAttractivePointService;
    private final KeywordService libraryKeywordService;
    private final KeywordServiceImpl keywordService;
    private final LibraryService libraryService;
    private final ApplicationEventPublisher eventPublisher;
    private final BlockService blockService;

    // TODO: 삭제될 레포지토리 의존성
    private final FeedRepository feedRepository;
    private final GenrePreferenceRepository genrePreferenceRepository;
    private final AvatarProfileRepository avatarProfileRepository;

    /**
     * 검색어(소셜명, 작가명)에 해당하는 소설 찾기
     *
     * @param query              검색할 작품명 or 작가명
     * @param page               페이지 네이션 페이지
     * @param size               페이지 네이션 사이즈
     * @param recordRecentSearch 이번 조회를 최근 검색어로 저장할지 여부
     * @param contentTypes       조회할 작품 유형 (없으면 소설만)
     * @return SearchedNovelsGetResponse
     */
    @Transactional(readOnly = true)
    public SearchedNovelsResponse searchNovels(User user, String query, int page, int size,
                                               boolean recordRecentSearch, List<ContentType> contentTypes) {
        PageRequest pageRequest = PageRequest.of(page, size);
        String searchQuery = sanitizeQuery(query);

        if (searchQuery.isBlank()) {
            return SearchedNovelsResponse.empty();
        }

        Page<Novel> novels = novelService.searchNovels(pageRequest, searchQuery,
                ContentType.orNovelOnly(contentTypes));

        List<NovelSummaryResponse> novelGetResponsePreviews = convertToNovelSummaries(novels.getContent());

        // 저장을 요청한 로그인 사용자의 검색만 검색 기록에 저장한다. 검색어가 비어 있으면 위에서 이미 반환된다.
        if (recordRecentSearch && user != null && user.getUserId() != null) {
            eventPublisher.publishEvent(new NovelSearchedEvent(user.getUserId(), searchQuery));
        }

        return SearchedNovelsResponse.of(novelGetResponsePreviews, novels.getTotalElements(), novels.hasNext());
    }

    // 상세 탐색 조건으로 작품을 조회한다. 작품 유형을 보내지 않으면 소설만 조회한다.
    //TODO: 추후 novelRating 제거
    @Transactional(readOnly = true)
    public FilteredNovelsResponse getFilteredNovels(List<String> genreNames, List<Integer> keywordIds, Boolean isCompleted,
                                                    Float novelRating, Float novelRatingStart, Float novelRatingEnd,
                                                    List<String> platformNames, List<ContentType> contentTypes,
                                                    int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size);

        List<Genre> genres = genreService.getGenresOrException(genreNames);

        List<Keyword> keywords = keywordService.getKeywordsOrException(keywordIds);

        List<ContentType> requestedContentTypes = ContentType.orNovelOnly(contentTypes);

        Page<Novel> novels;

        if (novelRating == null) {
            novels = novelService.findFilteredNovels(pageRequest, genres, keywords, isCompleted, novelRatingStart,
                    novelRatingEnd, platformNames, requestedContentTypes);
        } else {
            novels = novelService.findFilteredNovels(pageRequest, genres, keywords, isCompleted, novelRating,
                    novelRatingEnd, platformNames, requestedContentTypes);
        }

        List<NovelSummaryResponse> novelGetResponsePreviews = convertToNovelSummaries(novels.getContent());

        return FilteredNovelsResponse.of(novelGetResponsePreviews, novels.getTotalElements(), novels.hasNext());
    }

    @Transactional(readOnly = true)
    public NovelGetResponseBasic getNovelInfoBasic(User user, Long novelId) {
        Novel novel = novelService.getNovelWithStatisticsOrException(novelId);

        // TODO: Novel에 List<NovelGenre> 있는데 굳이?
        List<NovelGenre> novelGenres = novelService.getGenresByNovel(novel);

        return NovelGetResponseBasic.of(
                novel,
                libraryService.getLibraryOrNull(user, novel),
                getNovelGenreNames(novelGenres),
                getRepresentativeGenreImage(novelGenres),
                libraryService.getInterestCount(novel),
                feedRepository.countByNovelId(novelId)
        );
    }

    @Transactional(readOnly = true)
    public NovelGetResponseInfoTab getNovelInfoInfoTab(Long novelId) {
        Novel novel = novelService.getNovelOrException(novelId);

        return NovelGetResponseInfoTab.of(
                novel,
                novelService.getPlatforms(novel),
                libraryAttractivePointService.getAttractivePoints(novel),
                libraryKeywordService.getKeywordNameAndCount(novel),
                libraryService.getWatchingCount(novel),
                libraryService.getWatchedCount(novel),
                libraryService.getQuitCount(novel)
        );
    }

    // 선호 장르의 추천 작품과 집계 통계를 조회한다. 작품 유형을 보내지 않으면 소설만 추천한다.
    @Transactional(readOnly = true)
    public TasteNovelsGetResponse getTasteNovels(User user, List<ContentType> contentTypes) {
        // TODO: 선호하는 장르 리스트는 유저에서 가져오도록 해야함
        List<Genre> preferGenres = genrePreferenceRepository.findByUser(user)
                .stream()
                .map(GenrePreference::getGenre)
                .toList();

        List<Novel> tasteNovels = libraryService.getTasteNovels(preferGenres, ContentType.orNovelOnly(contentTypes));
        List<Long> tasteNovelIds = tasteNovels.stream()
                .map(Novel::getNovelId)
                .toList();
        Map<Long, Long> interestCounts = libraryService.getInterestCountsByNovelIds(tasteNovelIds);

        List<TasteNovelGetResponse> tasteNovelGetResponses = tasteNovels.stream()
                .map(tasteNovel -> TasteNovelGetResponse.of(
                        tasteNovel,
                        interestCounts.getOrDefault(tasteNovel.getNovelId(), 0L)
                ))
                .toList();

        return TasteNovelsGetResponse.of(tasteNovelGetResponses);
    }

    // 오늘의 발견 작품을 조회한다. 인기작 중 요청한 작품 유형(없으면 소설)만 남긴 뒤 무작위로 고른다.
    @Transactional(readOnly = true)
    public PopularNovelsGetResponse getTodayPopularNovels(User user, Integer keywordSize,
                                                          List<ContentType> contentTypes) {
        List<Long> novelIdsFromPopularNovel = novelService.filterNovelIdsByContentTypes(
                popularNovelService.getNovelIdsFromPopularNovel(), ContentType.orNovelOnly(contentTypes));
        List<Long> selectedNovelIdsFromPopularNovel = getSelectedNovelIdsFromPopularNovel(novelIdsFromPopularNovel);
        List<Novel> popularNovels = novelService.getSelectedPopularNovels(selectedNovelIdsFromPopularNovel);
        List<Long> blockedUserIds = user == null
                ? List.of()
                : blockService.findBlockRelationUserIds(user.getUserId());
        List<Feed> popularFeedsFromPopularNovels = feedRepository.findPopularFeedsByNovelIds(
                selectedNovelIdsFromPopularNovel,
                blockedUserIds
        );

        Map<Long, List<Keyword>> keywordMap = popularNovels.stream()
                .collect(Collectors.toMap(
                    Novel::getNovelId,
                    novel -> libraryKeywordService.getKeywords(novel).stream()
                            .map(UserNovelKeyword::getKeyword)
                            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                            .entrySet().stream()
                            .sorted(Map.Entry.<Keyword, Long>comparingByValue().reversed())
                            .limit(keywordSize)
                            .map(Map.Entry::getKey)
                            .collect(Collectors.toList())
                ));

        Map<Long, Feed> feedMap = createFeedMap(popularFeedsFromPopularNovels);
        Map<Long, AvatarProfile> avatarMap = createAvatarMap(feedMap);

        return PopularNovelsGetResponse.create(popularNovels, feedMap, avatarMap, keywordMap);
    }

    @Transactional(readOnly = true)
    // 검색어 자동완성 제목을 조회한다. 작품 유형을 보내지 않으면 소설 제목만 조회한다.
    public AutocompleteKeywordsResponse autocompleteKeywords(String searchQuery, int size,
                                                             List<ContentType> contentTypes) {
        List<String> autocompleteKeywords = novelService.getAutocompleteNovels(searchQuery, size,
                        ContentType.orNovelOnly(contentTypes))
                .stream()
                .map(Novel::getTitle)
                .toList();

        return new AutocompleteKeywordsResponse(autocompleteKeywords);
    }

    /**
     * 검색어 정제 메서 공백 제거 및 특수문자 필터링
     *
     * @param query 검색어
     * @return 필터링된 검색어
     */
    private String sanitizeQuery(String query) {
        if (query == null) {
            return "";
        }

        return query.replaceAll("\\s+", "")
                .replaceAll("[^a-zA-Z0-9가-힣]", "");
    }

    private List<NovelSummaryResponse> convertToNovelSummaries(List<Novel> novels) {
        List<Long> novelIds = novels.stream()
                .map(Novel::getNovelId)
                .toList();
        Map<Long, Long> interestCounts = libraryService.getInterestCountsByNovelIds(novelIds);
        return novels.stream()
                .map(novel -> NovelSummaryResponse.of(
                        novel,
                        interestCounts.getOrDefault(novel.getNovelId(), 0L)
                ))
                .toList();
    }

    private String getNovelGenreNames(List<NovelGenre> novelGenres) {
        return novelGenres.stream()
                .map(novelGenre -> getKoreanGenreName(novelGenre.getGenre().getGenreName()))
                .collect(Collectors.joining("/"));
    }

    private String getKoreanGenreName(String englishGenreName) {
        return Arrays.stream(GenreName.values())
                .filter(genreName -> genreName.getLabel().equalsIgnoreCase(englishGenreName))
                .findFirst()
                .map(GenreName::getKoreanLabel)
                .orElseThrow(
                        () -> new CustomGenreException(GENRE_NOT_FOUND, "Genre with the given genreName is not found"));
    }

    // 대표 장르(장르명 알파벳순 첫 장르)의 아이콘을 돌려준다. 피드의 대표 장르와 같은 장르다 (#666).
    private String getRepresentativeGenreImage(List<NovelGenre> novelGenres) {
        return NovelGenre.findRepresentativeGenre(novelGenres)
                .map(Genre::getGenreImage)
                .orElse(null);
    }

    private List<Long> getSelectedNovelIdsFromPopularNovel(List<Long> popularNovelIds) {
        Collections.shuffle(popularNovelIds);
        return popularNovelIds.size() > 10
                ? popularNovelIds.subList(0, 10)
                : popularNovelIds;
    }

    private Map<Long, Feed> createFeedMap(List<Feed> popularFeedsFromPopularNovels) {
        return popularFeedsFromPopularNovels.stream()
                .collect(Collectors.toMap(Feed::getNovelId, feed -> feed));
    }

    private Map<Long, AvatarProfile> createAvatarMap(Map<Long, Feed> feedMap) {
        Set<Long> avatarIds = feedMap.values()
                .stream()
                .map(feed -> feed.getUser().getAvatarProfileId())
                .collect(Collectors.toSet());

        List<AvatarProfile> avatars = avatarProfileRepository.findAllById(avatarIds);
        return avatars.stream()
                .collect(Collectors.toMap(AvatarProfile::getAvatarProfileId, avatar -> avatar));
    }

}
