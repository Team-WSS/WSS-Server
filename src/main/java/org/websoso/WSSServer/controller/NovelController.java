package org.websoso.WSSServer.controller;

import static org.springframework.http.HttpStatus.OK;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.websoso.WSSServer.application.SearchNovelApplication;
import org.websoso.WSSServer.domain.common.ContentTypeFilter;
import org.websoso.WSSServer.dto.novel.AutocompleteKeywordsResponse;
import org.websoso.WSSServer.dto.novel.FilteredNovelsResponse;
import org.websoso.WSSServer.dto.novel.SearchedNovelsResponse;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.dto.novel.NovelGetResponseBasic;
import org.websoso.WSSServer.dto.novel.NovelGetResponseFeedTab;
import org.websoso.WSSServer.dto.novel.NovelGetResponseInfoTab;
import org.websoso.WSSServer.dto.popularNovel.PopularNovelsGetResponse;
import org.websoso.WSSServer.dto.userNovel.TasteNovelsGetResponse;

@RestController
@RequestMapping("/novels")
@RequiredArgsConstructor
public class NovelController {

    private final SearchNovelApplication searchNovelApplication;

    /**
     * 검색어를 사용해서 소설을 찾는다.
     *
     * @param query              검색할 작품명 or 작가명
     * @param page               페이지 네이션 페이지
     * @param size               페이지 네이션 사이즈
     * @param recordRecentSearch 이번 조회를 최근 검색어로 저장할지 여부. 생략하면 기존 동작대로 저장한다.
     * @param contentType  작품 유형(NOVEL, WEBTOON, ALL). 생략하면 소설만 조회한다.
     * @return SearchedNovelsResponse
     */
    @GetMapping
    public ResponseEntity<SearchedNovelsResponse> searchNovels(@AuthenticationPrincipal User user,
                                                               @RequestParam(required = false) String query,
                                                               @RequestParam int page,
                                                               @RequestParam int size,
                                                               @RequestParam(required = false, defaultValue = "true")
                                                               boolean recordRecentSearch,
                                                               @RequestParam(required = false)
                                                               ContentTypeFilter contentType) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.searchNovels(user, query, page, size, recordRecentSearch,
                        ContentTypeFilter.toContentTypes(contentType)));
    }

    /**
     * 검색어를 사용해서 소설을 찾는다.
     *
     * @param query        검색할 작품명
     * @param contentType  작품 유형(NOVEL, WEBTOON, ALL). 생략하면 소설만 조회한다.
     * @return SearchedNovelsResponse
     */
    @GetMapping("/autocomplete")
    public ResponseEntity<AutocompleteKeywordsResponse> autocomplete(@RequestParam String query,
                                                                     @RequestParam(defaultValue = "10") int size,
                                                                     @RequestParam(required = false)
                                                                     ContentTypeFilter contentType) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.autocompleteKeywords(query, size,
                        ContentTypeFilter.toContentTypes(contentType)));
    }

    /**
     * 상세 탐색 API
     *
     * @param genres      장르 리스트
     * @param isCompleted 완결 여부
     * @param novelRating 소설 평점
     * @param keywordIds   키워드 리스트
     * @param contentType  작품 유형(NOVEL, WEBTOON, ALL). 생략하면 소설만 조회한다.
     * @param page         페이지
     * @param size         사이즈
     * @return FilteredNovelsGetResponse
     */
    @GetMapping("/filtered")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<FilteredNovelsResponse> getFilteredNovels(
            @RequestParam(required = false) List<String> genres,
            @RequestParam(required = false) Boolean isCompleted,
            @Deprecated @RequestParam(required = false) Float novelRating,
            @RequestParam(required = false, defaultValue = "0.0") Float novelRatingStart,
            @RequestParam(required = false, defaultValue = "5.0") Float novelRatingEnd,
            @RequestParam(required = false) List<Integer> keywordIds,
            @RequestParam(required = false) List<String> platformNames,
            @RequestParam(required = false) ContentTypeFilter contentType,
            @RequestParam int page,
            @RequestParam int size) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.getFilteredNovels(genres, keywordIds, isCompleted, novelRating,
                        novelRatingStart, novelRatingEnd, platformNames, ContentTypeFilter.toContentTypes(contentType), page, size));
    }

    /**
     * 작품정보 조회 API (기본)
     *
     * @param user    로그인 유저 객체
     * @param novelId 소설 ID
     * @return NovelGetResponseBasic
     */
    @GetMapping("/{novelId}")
    public ResponseEntity<NovelGetResponseBasic> getNovelInfoBasic(@AuthenticationPrincipal User user,
                                                                   @PathVariable Long novelId) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.getNovelInfoBasic(user, novelId));
    }

    /**
     * 작품정보 조회 API (정보탭)
     *
     * @param novelId 소설 ID
     * @return NovelGetResponseInfoTab
     */
    @GetMapping("/{novelId}/info")
    public ResponseEntity<NovelGetResponseInfoTab> getNovelInfoInfoTab(@PathVariable Long novelId) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.getNovelInfoInfoTab(novelId));
    }

    /**
     * 인기있는 소설 조회 API (오늘의 발견)
     *
     * @param user         로그인 유저 객체
     * @param contentType  작품 유형(NOVEL, WEBTOON, ALL). 생략하면 소설만 조회한다.
     * @return PopularNovelsGetResponse
     */
    @GetMapping("/popular")
    public ResponseEntity<PopularNovelsGetResponse> getTodayPopularNovels(@AuthenticationPrincipal User user,
                                                                          @RequestParam(required = false, defaultValue = "2") Integer keywordSize,
                                                                          @RequestParam(required = false)
                                                                          ContentTypeFilter contentType) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.getTodayPopularNovels(user, keywordSize,
                        ContentTypeFilter.toContentTypes(contentType)));
    }

    /**
     * 취향에 해당하는 작품 조회 API (취향 추천 작품 조회)
     *
     * @param user         로그인 유저 객체
     * @param contentType  작품 유형(NOVEL, WEBTOON, ALL). 생략하면 소설만 조회한다.
     * @return TasteNovelsGetResponse
     */
    @GetMapping("/taste")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TasteNovelsGetResponse> getTasteNovels(@AuthenticationPrincipal User user,
                                                                 @RequestParam(required = false)
                                                                 ContentTypeFilter contentType) {
        return ResponseEntity
                .status(OK)
                .body(searchNovelApplication.getTasteNovels(user, ContentTypeFilter.toContentTypes(contentType)));
    }

}
