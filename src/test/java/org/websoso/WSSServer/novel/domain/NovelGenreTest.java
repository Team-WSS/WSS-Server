package org.websoso.WSSServer.novel.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.websoso.WSSServer.domain.Genre;

/**
 * 작품 대표 장르(장르명 알파벳순 첫 장르) 기준을 검증한다 (#666).
 */
class NovelGenreTest {

    @DisplayName("장르가 여러 개면 저장 순서와 관계없이 장르명 알파벳순 첫 장르를 대표 장르로 고른다")
    @Test
    void picksAlphabeticallyFirstGenre() {
        assertThat(representativeOf("daily", "comedy")).isEqualTo("comedy");
        assertThat(representativeOf("comedy", "daily")).isEqualTo("comedy");
    }

    @DisplayName("피드 목록 쿼리의 MySQL 정렬 규칙처럼 대소문자를 구분하지 않고 비교한다")
    @Test
    void comparesGenreNamesIgnoringCase() {
        assertThat(representativeOf("BL", "action")).isEqualTo("action");
        assertThat(representativeOf("GL", "drama")).isEqualTo("drama");
        assertThat(representativeOf("romance", "BL")).isEqualTo("BL");
    }

    @DisplayName("장르가 없으면 대표 장르가 없다")
    @Test
    void hasNoRepresentativeGenreWithoutGenres() {
        assertThat(NovelGenre.findRepresentativeGenre(List.of())).isEmpty();
    }

    @DisplayName("작품의 대표 장르명도 같은 기준을 따르고, 장르가 없으면 null이다")
    @Test
    void novelFirstGenreNameFollowsSameRule() {
        Novel novel = BeanUtils.instantiateClass(Novel.class);
        assertThat(novel.getFirstGenreName()).isNull();

        ReflectionTestUtils.setField(novel, "novelGenres", novelGenres("daily", "comedy"));
        assertThat(novel.getFirstGenreName()).isEqualTo("comedy");
    }

    // 주어진 장르명 순서대로 저장된 작품 장르의 대표 장르명을 돌려준다.
    private String representativeOf(String... genreNames) {
        return NovelGenre.findRepresentativeGenre(novelGenres(genreNames))
                .map(Genre::getGenreName)
                .orElseThrow();
    }

    // 주어진 장르명 순서대로 작품 장르 목록을 만든다.
    private List<NovelGenre> novelGenres(String... genreNames) {
        return Arrays.stream(genreNames)
                .map(name -> {
                    Genre genre = BeanUtils.instantiateClass(Genre.class);
                    ReflectionTestUtils.setField(genre, "genreName", name);
                    NovelGenre novelGenre = BeanUtils.instantiateClass(NovelGenre.class);
                    ReflectionTestUtils.setField(novelGenre, "genre", genre);
                    return novelGenre;
                })
                .toList();
    }
}
