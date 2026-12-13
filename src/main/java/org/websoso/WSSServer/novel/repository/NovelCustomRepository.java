package org.websoso.WSSServer.novel.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.library.domain.Keyword;
import org.websoso.WSSServer.novel.domain.Novel;

public interface NovelCustomRepository {

    Optional<Novel> findByIdWithStatistics(Long novelId);

    Page<Novel> findSearchedNovels(Pageable pageable, String query, List<ContentType> contentTypes);

    Page<Novel> findFilteredNovels(Pageable pageable, List<Genre> genres, Boolean isCompleted, Float novelRatingStart,
                                   Float novelRatingEnd, List<Keyword> keywords, List<String> platformNames,
                                   List<ContentType> contentTypes);

    List<Novel> findAutocompleteNovels(String searchQuery, int limitSize, List<ContentType> contentTypes);

    List<Novel> findAllByNovelIdInWithGenres(List<Long> novelIds);
}
