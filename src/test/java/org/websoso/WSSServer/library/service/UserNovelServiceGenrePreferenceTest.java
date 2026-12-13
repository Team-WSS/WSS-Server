package org.websoso.WSSServer.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class UserNovelServiceGenrePreferenceTest {

    private static final long OWNER_ID = 1L;
    private static final List<String> FEMALE_PRIORITY = List.of(
            "romance", "romanceFantasy", "fantasy", "modernFantasy", "wuxia", "drama", "mystery", "lightNovel", "BL"
    );

    @InjectMocks
    private UserNovelService userNovelService;

    @Mock
    private UserService userService;

    @Mock
    private GenreRepository genreRepository;

    @Mock
    private UserNovelRepository userNovelRepository;

    @DisplayName("웹툰 DDL로 추가된 신규 장르는 선호 장르 응답과 집계에서 제외한다")
    @Test
    void excludesGenresUnknownToReleasedApps() {
        List<Genre> genres = new ArrayList<>();
        FEMALE_PRIORITY.forEach(name -> genres.add(genre(name)));
        Genre action = genre("action");
        genres.add(action);
        genres.add(genre("daily"));
        genres.add(genre("GL"));
        Genre fantasy = genres.get(FEMALE_PRIORITY.indexOf("fantasy"));

        User owner = mock(User.class);
        given(owner.getGender()).willReturn(Gender.F);
        given(userService.getUserOrException(OWNER_ID)).willReturn(owner);
        given(genreRepository.findAll()).willReturn(genres);
        List<UserNovel> library = List.of(userNovelWithGenres(fantasy, action), userNovelWithGenres(action));
        given(userNovelRepository.findUserNovelByUser(owner)).willReturn(library);

        UserGenrePreferencesGetResponse response = userNovelService.getUserGenrePreferences(owner, OWNER_ID);

        List<String> names = response.genrePreferences().stream()
                .map(UserGenrePreferenceGetResponse::genreName)
                .toList();
        assertThat(names).hasSize(FEMALE_PRIORITY.size())
                .doesNotContain("action", "daily", "GL")
                .startsWith("fantasy");
        assertThat(response.genrePreferences().get(0).genreCount()).isEqualTo(1L);
        assertThat(names.subList(1, names.size()))
                .containsExactlyElementsOf(FEMALE_PRIORITY.stream().filter(name -> !name.equals("fantasy")).toList());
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
