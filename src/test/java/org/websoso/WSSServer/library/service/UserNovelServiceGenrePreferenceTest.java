package org.websoso.WSSServer.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.websoso.WSSServer.domain.common.ContentType.NOVEL;
import static org.websoso.WSSServer.domain.common.ContentType.WEBTOON;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.common.Gender;
import org.websoso.WSSServer.dto.userNovel.UserGenrePreferenceGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserGenrePreferencesGetResponse;
import org.websoso.WSSServer.library.domain.UserNovel;
import org.websoso.WSSServer.library.repository.UserNovelRepository;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.domain.NovelGenre;
import org.websoso.WSSServer.repository.GenreRepository;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserNovelServiceGenrePreferenceTest {

    private static final long OWNER_ID = 1L;
    private static final List<String> FEMALE_PRIORITY = List.of(
            "romance", "romanceFantasy", "fantasy", "modernFantasy", "wuxia", "drama", "mystery", "lightNovel", "BL"
    );
    private static final List<String> WEBTOON_GENRES = List.of("action", "daily", "comedy", "sports", "GL");

    @InjectMocks
    private UserNovelService userNovelService;

    @Mock
    private UserService userService;

    @Mock
    private GenreRepository genreRepository;

    @Mock
    private UserNovelRepository userNovelRepository;

    private Map<String, Genre> genres;
    private User owner;

    @BeforeEach
    void setUp() {
        List<String> names = new ArrayList<>(FEMALE_PRIORITY);
        names.addAll(WEBTOON_GENRES);
        genres = names.stream().collect(Collectors.toMap(Function.identity(), UserNovelServiceGenrePreferenceTest::genre,
                (a, b) -> a, java.util.LinkedHashMap::new));

        owner = mock(User.class);
        given(owner.getGender()).willReturn(Gender.F);
        given(userService.getUserOrException(OWNER_ID)).willReturn(owner);
        given(genreRepository.findAll()).willReturn(List.copyOf(genres.values()));
        List<UserNovel> library = List.of(
                userNovelWithGenres(genres.get("fantasy"), genres.get("action")),
                userNovelWithGenres(genres.get("action")));
        given(userNovelRepository.findUserNovelByUser(owner)).willReturn(library);
    }

    @DisplayName("작품 유형을 보내지 않은 기존 앱에는 신규 장르를 응답과 집계에서 제외한다")
    @Test
    void excludesGenresUnknownToReleasedApps() {
        UserGenrePreferencesGetResponse response = userNovelService.getUserGenrePreferences(owner, OWNER_ID, null);

        List<String> names = genreNames(response);
        assertThat(names).hasSize(FEMALE_PRIORITY.size())
                .doesNotContainAnyElementsOf(WEBTOON_GENRES)
                .startsWith("fantasy");
        assertThat(response.genrePreferences().get(0).genreCount()).isEqualTo(1L);
        assertThat(names.subList(1, names.size()))
                .containsExactlyElementsOf(FEMALE_PRIORITY.stream().filter(name -> !name.equals("fantasy")).toList());
    }

    @DisplayName("웹툰을 포함해 요청하면 유형별 장르 범위로 집계하고 신규 장르는 기존 우선순위 뒤에 둔다")
    @Test
    void includesScopedGenresWhenWebtoonIsRequested() {
        given(genreRepository.findAllInScopeOf(List.of(NOVEL, WEBTOON))).willReturn(List.copyOf(genres.values()));

        UserGenrePreferencesGetResponse response = userNovelService.getUserGenrePreferences(
                owner, OWNER_ID, List.of(NOVEL, WEBTOON, NOVEL));

        List<String> names = genreNames(response);
        assertThat(names).hasSize(FEMALE_PRIORITY.size() + WEBTOON_GENRES.size());
        assertThat(names.subList(0, 2)).containsExactly("action", "fantasy");
        assertThat(response.genrePreferences().get(0).genreCount()).isEqualTo(2L);
        assertThat(names.subList(names.size() - 4, names.size())).containsExactly("daily", "comedy", "sports", "GL");
    }

    // 웹툰 장르 범위에는 현판·라노벨이 없다. 우선순위 목록의 장르가 빠져도 오류 없이 정렬해야 한다.
    @DisplayName("웹툰만 요청하면 웹툰 장르 범위만 응답하고 범위에 없는 소설 장르가 있어도 실패하지 않는다")
    @Test
    void respondsWebtoonScopeOnly() {
        List<Genre> webtoonScope = genres.entrySet().stream()
                .filter(entry -> !List.of("modernFantasy", "lightNovel").contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .toList();
        given(genreRepository.findAllInScopeOf(List.of(WEBTOON))).willReturn(webtoonScope);

        UserGenrePreferencesGetResponse response = userNovelService.getUserGenrePreferences(
                owner, OWNER_ID, List.of(WEBTOON));

        assertThat(genreNames(response)).hasSize(12).doesNotContain("modernFantasy", "lightNovel")
                .startsWith("action", "fantasy");
    }

    // 응답의 장르 이름을 순서대로 꺼낸다.
    private static List<String> genreNames(UserGenrePreferencesGetResponse response) {
        return response.genrePreferences().stream()
                .map(UserGenrePreferenceGetResponse::genreName)
                .toList();
    }

    // 장르 이름만 응답하는 장르 목 객체를 만든다.
    private static Genre genre(String name) {
        Genre genre = mock(Genre.class);
        given(genre.getGenreName()).willReturn(name);
        return genre;
    }

    // 주어진 장르들이 연결된 작품을 서재에 담은 UserNovel 목 객체를 만든다.
    private static UserNovel userNovelWithGenres(Genre... genres) {
        List<NovelGenre> novelGenres = new ArrayList<>();
        for (Genre genre : genres) {
            NovelGenre novelGenre = mock(NovelGenre.class);
            given(novelGenre.getGenre()).willReturn(genre);
            novelGenres.add(novelGenre);
        }
        Novel novel = mock(Novel.class);
        given(novel.getNovelGenres()).willReturn(novelGenres);
        UserNovel userNovel = mock(UserNovel.class);
        given(userNovel.getNovel()).willReturn(novel);
        return userNovel;
    }
}
