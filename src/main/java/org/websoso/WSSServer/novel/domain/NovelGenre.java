package org.websoso.WSSServer.novel.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.websoso.WSSServer.domain.Genre;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NovelGenre {

    /**
     * 대표 장르 순서. 장르명을 대소문자 구분 없이 알파벳순으로 비교한다.
     * 피드 목록 쿼리의 MIN(genre_name)이 MySQL 정렬 규칙(utf8mb4_0900_ai_ci)상 대소문자를 구분하지 않으므로 같은 기준을 쓴다.
     */
    private static final Comparator<Genre> REPRESENTATIVE_GENRE_ORDER =
            Comparator.comparing(Genre::getGenreName, String.CASE_INSENSITIVE_ORDER);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long novelGenreId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "novel_id")
    private Novel novel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "genre_id")
    private Genre genre;

    /**
     * 작품의 대표 장르를 고른다. 장르가 여러 개면 장르명 알파벳순 첫 장르이고, 장르가 없으면 비어 있다 (#666).
     */
    public static Optional<Genre> findRepresentativeGenre(Collection<NovelGenre> novelGenres) {
        return novelGenres.stream()
                .map(NovelGenre::getGenre)
                .min(REPRESENTATIVE_GENRE_ORDER);
    }

}
