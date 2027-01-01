package org.websoso.WSSServer.novel.domain;

import static jakarta.persistence.GenerationType.IDENTITY;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.library.domain.UserNovel;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Novel {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long novelId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(columnDefinition = "text", nullable = false)
    private String novelImage;

    @Column(columnDefinition = "text", nullable = false)
    private String novelDescription;

    @Column(columnDefinition = "Boolean default false", nullable = false)
    private Boolean isCompleted;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(16) default 'NOVEL'", nullable = false)
    private ContentType contentType = ContentType.NOVEL;

    @OneToOne(mappedBy = "novel", fetch = FetchType.LAZY)
    private NovelStatistics novelStatistics;

    @OneToMany(mappedBy = "novel", fetch = FetchType.LAZY)
    private List<UserNovel> userNovels = new ArrayList<>();

    @OneToMany(mappedBy = "novel", fetch = FetchType.LAZY)
    private List<NovelGenre> novelGenres = new ArrayList<>();

    @OneToMany(mappedBy = "novel", fetch = FetchType.LAZY)
    private List<NovelPlatform> novelPlatforms = new ArrayList<>();

    /**
     * 대표 장르명. 장르가 여러 개면 장르명 알파벳순 첫 장르이고, 장르가 없으면 null이다 (#666).
     */
    public String getFirstGenreName() {
        return NovelGenre.findRepresentativeGenre(novelGenres)
                .map(Genre::getGenreName)
                .orElse(null);
    }

}
