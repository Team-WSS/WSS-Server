package org.websoso.WSSServer.library.service;

import static org.websoso.WSSServer.domain.common.Gender.M;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.websoso.WSSServer.library.domain.AttractivePoint;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.library.domain.Keyword;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.domain.NovelGenre;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.library.domain.UserNovel;
import org.websoso.WSSServer.library.domain.UserNovelAttractivePoint;
import org.websoso.WSSServer.library.domain.UserNovelKeyword;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.domain.common.Gender;
import org.websoso.WSSServer.domain.common.SortCriteria;
import org.websoso.WSSServer.domain.common.UserNovelSortType;
import org.websoso.WSSServer.dto.keyword.KeywordGetResponse;
import org.websoso.WSSServer.dto.keyword.KeywordPopularGetResponse;
import org.websoso.WSSServer.dto.user.UserNovelCountGetResponse;
import org.websoso.WSSServer.dto.userNovel.TasteKeywordGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserGenrePreferenceGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserGenrePreferencesGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserNovelAndNovelGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserNovelAndNovelGetResponseLegacy;
import org.websoso.WSSServer.dto.userNovel.UserNovelAndNovelsGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserNovelAndNovelsGetResponseLegacy;
import org.websoso.WSSServer.dto.userNovel.UserNovelsV2GetResponse;
import org.websoso.WSSServer.dto.userNovel.UserTasteAttractivePointPreferencesAndKeywordsGetResponse;
import org.websoso.WSSServer.feed.feed.repository.FeedRepository;
import org.websoso.WSSServer.library.util.CursorCodec;
import org.websoso.WSSServer.library.repository.cursor.UserNovelCursor;
import org.websoso.WSSServer.library.repository.UserNovelKeywordRepository;
import org.websoso.WSSServer.repository.GenreRepository;
import org.websoso.WSSServer.library.repository.UserNovelRepository;
import org.websoso.WSSServer.user.service.UserService;

// TODO: 남아있는 코드는 User Controller에서 사용중이라 일단 유지
@Service
@RequiredArgsConstructor
@Transactional
public class UserNovelService {

    private final UserNovelRepository userNovelRepository;
    private final UserService userService;
    private final GenreRepository genreRepository;
    private final FeedRepository feedRepository;
    private final CursorCodec cursorCodec;
    private final UserNovelKeywordRepository userNovelKeywordRepository;

    // TODO: 성별·웹툰 우선순위 장르 목록과 앱 지원 장르 판단은 Genre 도메인의 일급 함수로 이전한다 (#664 리뷰).
    private static final List<String> priorityGenreNamesOfMale = List.of(
            "fantasy", "modernFantasy", "wuxia", "drama", "mystery", "lightNovel", "romance", "romanceFantasy", "BL"
    );
    private static final List<String> priorityGenreNamesOfFemale = List.of(
            "romance", "romanceFantasy", "fantasy", "modernFantasy", "wuxia", "drama", "mystery", "lightNovel", "BL"
    );
    // 웹툰 신규 장르는 성별과 관계없이 기존 장르 뒤에 이 순서로 둔다.
    private static final List<String> priorityGenreNamesOfWebtoon = List.of(
            "action", "daily", "comedy", "sports", "GL"
    );

    @Transactional(readOnly = true)
    public UserNovelCountGetResponse getUserNovelStatistics(User visitor, Long ownerId) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        return userNovelRepository.findUserNovelStatistics(ownerId);
    }

    @Transactional(readOnly = true)
    public UserNovelAndNovelsGetResponse getUserNovelsAndNovels(User visitor, Long ownerId, Boolean isInterest,
                                                                List<String> readStatuses,
                                                                List<String> attractivePoints, Float novelRating,
                                                                String query, Long lastUserNovelId, int size,
                                                                SortCriteria sortCriteria, LocalDateTime updatedSince) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        boolean isOwner = isOwner(visitor, ownerId);
        boolean isAscending = sortCriteria.isOld();

        List<UserNovel> userNovels = userNovelRepository.findFilteredUserNovels(ownerId, isInterest, readStatuses,
                attractivePoints, novelRating, query, lastUserNovelId, size, isAscending, updatedSince);

        Long totalCount = userNovelRepository.countByUserIdAndFilters(ownerId, isInterest, readStatuses,
                attractivePoints, novelRating, query, updatedSince);

        boolean isLoadable = userNovels.size() == size;

        List<UserNovelAndNovelGetResponse> userNovelAndNovelGetResponses = buildUserNovelAndNovelGetResponses(
                userNovels, ownerId, isOwner);

        return new UserNovelAndNovelsGetResponse(totalCount, isLoadable, userNovelAndNovelGetResponses);
    }

    // 서재 V2 필터·정렬·커서로 사용자의 서재를 조회한다. 작품 유형을 보내지 않으면 모든 유형을 조회한다.
    @Transactional(readOnly = true)
    public UserNovelsV2GetResponse getUserNovelsAndNovelsV2(User visitor, Long ownerId, String cursor, int size,
                                                            String sortType, Boolean isInterest,
                                                            List<String> readStatuses, List<String> genres,
                                                            Boolean isCompleted, Float ratingMin, Float ratingMax,
                                                            Boolean unratedOnly, List<String> attractivePoints,
                                                            List<String> keywords, List<ContentType> contentTypes) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        boolean isOwner = isOwner(visitor, ownerId);
        UserNovelSortType userNovelSortType = UserNovelSortType.of(sortType);
        UserNovelCursor userNovelCursor = cursorCodec.decode(cursor);

        int requestSize = Math.max(size, 0);
        List<UserNovel> fetchedUserNovels = userNovelRepository.findFilteredUserNovelsV2(ownerId, isInterest,
                readStatuses, genres, isCompleted, ratingMin, ratingMax, unratedOnly, attractivePoints, keywords,
                contentTypes, userNovelCursor, requestSize + 1, userNovelSortType);

        boolean isLoadable = requestSize > 0 && fetchedUserNovels.size() > requestSize;
        List<UserNovel> userNovels = requestSize == 0
                ? List.of()
                : isLoadable
                        ? fetchedUserNovels.subList(0, requestSize)
                        : fetchedUserNovels;

        Long totalCount = userNovelRepository.countByUserIdAndFiltersV2(ownerId, isInterest, readStatuses, genres,
                isCompleted, ratingMin, ratingMax, unratedOnly, attractivePoints, keywords, contentTypes);

        List<UserNovelAndNovelGetResponse> userNovelAndNovelGetResponses = buildUserNovelAndNovelGetResponses(
                userNovels, ownerId, isOwner);

        String nextCursor = isLoadable && !userNovels.isEmpty()
                ? cursorCodec.encode(toCursor(userNovels.get(userNovels.size() - 1)))
                : null;

        return new UserNovelsV2GetResponse(totalCount, isLoadable, nextCursor, userNovelAndNovelGetResponses);
    }

    @Transactional(readOnly = true)
    public KeywordPopularGetResponse getUserNovelKeywordsV2(User visitor, Long ownerId) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        List<KeywordGetResponse> keywords = userNovelKeywordRepository.findKeywordsByUserIdOrderByCountDesc(ownerId)
                .stream()
                .map(KeywordGetResponse::of)
                .toList();

        return KeywordPopularGetResponse.of(keywords);
    }

    @Transactional(readOnly = true)
    public UserNovelAndNovelsGetResponseLegacy getUserNovelsAndNovelsLegacy(User visitor, Long ownerId,
                                                                            String readStatus,
                                                                            Long lastUserNovelId, int size,
                                                                            SortCriteria sortCriteria) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        boolean isAscending = sortCriteria.isOld();
        List<String> readStatuses = null;
        Boolean isInterest = null;

        if ("INTEREST".equalsIgnoreCase(readStatus)) {
            isInterest = true;
        } else {
            readStatuses = List.of(readStatus);
        }

        List<UserNovel> userNovels = userNovelRepository.findFilteredUserNovels(ownerId, isInterest, readStatuses,
                null, null, null, lastUserNovelId, size, isAscending, null);

        Long totalCount = userNovelRepository.countByUserIdAndFilters(ownerId, isInterest, readStatuses,
                null, null, null, null);

        boolean isLoadable = userNovels.size() == size;

        List<UserNovelAndNovelGetResponseLegacy> userNovelAndNovelGetResponseLegacies = userNovels.stream()
                .map(UserNovelAndNovelGetResponseLegacy::of)
                .toList();

        return new UserNovelAndNovelsGetResponseLegacy(totalCount, isLoadable, userNovelAndNovelGetResponseLegacies);
    }

    private List<UserNovelAndNovelGetResponse> buildUserNovelAndNovelGetResponses(List<UserNovel> userNovels,
                                                                                  Long ownerId, boolean isOwner) {
        Map<Long, List<String>> feedMap = getFeedsGroupedByNovel(userNovels, ownerId, isOwner);

        return userNovels.stream()
                .map(userNovel -> {
                    Long novelId = userNovel.getNovel().getNovelId();
                    List<String> feeds = feedMap.getOrDefault(novelId, List.of());
                    return UserNovelAndNovelGetResponse.from(userNovel, feeds);
                })
                .toList();
    }

    // 조회 결과의 마지막 항목을 다음 페이지 조회용 커서로 변환한다.
    private UserNovelCursor toCursor(UserNovel userNovel) {
        return new UserNovelCursor(
                userNovel.getUserNovelRating(),
                userNovel.getCreatedDate(),
                userNovel.getUserNovelId(),
                Float.compare(userNovel.getUserNovelRating(), 0.0f) != 0,
                userNovel.getReadDate(),
                userNovel.getNovel().getTitle()
        );
    }

    private Map<Long, List<String>> getFeedsGroupedByNovel(List<UserNovel> userNovels, Long ownerId, boolean isOwner) {
        List<Long> novelIds = userNovels.stream()
                .map(un -> un.getNovel().getNovelId())
                .distinct()
                .toList();

        List<Feed> feeds = isOwner
                ? feedRepository.findByUserUserIdAndIsHiddenFalseAndNovelIdIn(ownerId, novelIds)
                : feedRepository.findByUserUserIdAndIsHiddenFalseAndNovelIdInAndIsPublicTrueAndIsSpoilerFalse(ownerId,
                        novelIds);

        return feeds.stream()
                .collect(Collectors.groupingBy(Feed::getNovelId,
                        Collectors.mapping(Feed::getFeedContent, Collectors.toList())));
    }

    // 마이페이지 장르 취향을 집계한다. 작품 유형을 보내지 않으면 기존 앱이 아는 소설 장르만, 보내면 유형별 장르 범위를 응답한다.
    @Transactional(readOnly = true)
    public UserGenrePreferencesGetResponse getUserGenrePreferences(User visitor, Long ownerId,
                                                                   List<ContentType> contentTypes) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        //TODO genreMap은 Genre의 변화가 없다면 매번 repository에서 가져올 필요가 없음 -> 캐싱하여 사용하도록 리팩터링
        List<Genre> targetGenres = getPreferenceTargetGenres(contentTypes);
        Set<String> targetGenreNames = targetGenres.stream()
                .map(Genre::getGenreName)
                .collect(Collectors.toSet());

        Map<Genre, Long> myGenreCountMap = userNovelRepository.findUserNovelByUser(owner)
                .stream()
                .map(UserNovel::getNovel)
                .map(Novel::getNovelGenres)
                .flatMap(List::stream)
                .map(NovelGenre::getGenre)
                .filter(genre -> targetGenreNames.contains(genre.getGenreName()))
                .collect(Collectors.groupingBy(genre -> genre, Collectors.counting()));

        targetGenres.forEach(genre -> myGenreCountMap.putIfAbsent(genre, 0L));

        List<String> priorityGenreNames = getPriorityGenreNames(owner.getGender());

        List<UserGenrePreferenceGetResponse> genrePreferences = myGenreCountMap.entrySet()
                .stream()
                .sorted(Map.Entry.<Genre, Long>comparingByValue().reversed()
                        .thenComparing(entry -> priorityIndex(priorityGenreNames, entry.getKey())))
                .map(preferGenre -> UserGenrePreferenceGetResponse.of(preferGenre.getKey(), preferGenre.getValue()))
                .toList();

        return UserGenrePreferencesGetResponse.of(genrePreferences);
    }

    // 선호 장르 응답 대상 장르를 고른다. 작품 유형을 보내지 않은 기존 앱에는 앱이 아는 소설 장르만 준다.
    private List<Genre> getPreferenceTargetGenres(List<ContentType> contentTypes) {
        if (contentTypes == null || contentTypes.isEmpty()) {
            return genreRepository.findAll().stream()
                    .filter(UserNovelService::isAppSupportedGenre)
                    .toList();
        }
        return genreRepository.findAllInScopeOf(contentTypes.stream().distinct().toList());
    }

    /**
     * 출시된 앱이 아는 기존 소설 장르(성별 우선순위 목록의 9개)인지 확인한다.
     * TODO: 출시된 iOS는 모르는 장르명을 받으면 마이페이지 전체가 실패하므로 작품 유형을 보내지 않는 앱에는
     *  신규 장르(액션·일상·개그·스포츠·GL)를 주지 않는다. 웹툰을 모르는 앱 버전이 사라지면 해제한다 (#662, #663).
     */
    private static boolean isAppSupportedGenre(Genre genre) {
        return priorityGenreNamesOfFemale.contains(genre.getGenreName());
    }

    // 성별 우선순위 장르 뒤에 웹툰 신규 장르 순서를 붙여 0건 장르의 정렬 기준을 만든다.
    private static List<String> getPriorityGenreNames(Gender gender) {
        List<String> novelGenreNames = M.equals(gender)
                ? priorityGenreNamesOfMale
                : priorityGenreNamesOfFemale;
        return Stream.concat(novelGenreNames.stream(), priorityGenreNamesOfWebtoon.stream()).toList();
    }

    // 우선순위 목록에서 장르의 순서를 구한다. 목록에 없는 장르는 맨 뒤로 보낸다.
    private static int priorityIndex(List<String> priorityGenreNames, Genre genre) {
        int index = priorityGenreNames.indexOf(genre.getGenreName());
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    private static boolean isOwner(User visitor, Long ownerId) {
        //TODO 현재는 비로그인 회원인 경우
        return visitor != null && visitor.getUserId().equals(ownerId);
    }

    @Transactional(readOnly = true)
    public UserTasteAttractivePointPreferencesAndKeywordsGetResponse getUserAttractivePointsAndKeywords(User visitor,
                                                                                                        Long ownerId) {
        User owner = userService.getUserOrException(ownerId);
        Long visitorId = visitor == null ? null : visitor.getUserId();
        userService.validateProfileAccessible(owner, visitorId);

        List<UserNovel> ownerUserNovels = userNovelRepository.findUserNovelByUser(owner);

        Map<String, Long> ownerAttractivePointCountMap = ownerUserNovels.stream()
                .map(UserNovel::getUserNovelAttractivePoints)
                .flatMap(List::stream)
                .map(UserNovelAttractivePoint::getAttractivePoint)
                .collect(Collectors.groupingBy(AttractivePoint::getAttractivePointName, Collectors.counting()));

        List<String> top3OwnerAttractivePointNames = ownerAttractivePointCountMap.entrySet()
                .stream()
                .sorted(Entry.<String, Long>comparingByValue().reversed())
                .limit(3)
                .map(Entry::getKey)
                .toList();

        Map<String, Long> tasteAttractivePoints = ownerUserNovels.stream()
                .map(UserNovel::getUserNovelKeywords)
                .flatMap(List::stream)
                .map(UserNovelKeyword::getKeyword)
                .collect(Collectors.groupingBy(Keyword::getKeywordName, Collectors.counting()))
                .entrySet()
                .stream()
                .sorted(Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new));

        List<TasteKeywordGetResponse> tasteKeywordGetResponses = tasteAttractivePoints.entrySet()
                .stream()
                .map(TasteKeywordGetResponse::of)
                .toList();

        return UserTasteAttractivePointPreferencesAndKeywordsGetResponse.of(
                top3OwnerAttractivePointNames, tasteKeywordGetResponses);
    }

}
