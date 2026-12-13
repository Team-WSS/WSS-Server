package org.websoso.WSSServer.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.common.ContentType;

@Repository
public interface GenreRepository extends JpaRepository<Genre, Byte> {

    Optional<Genre> findByGenreName(String name);

    List<Genre> findByGenreNameIn(List<String> genreNames);

    /**
     * 작품 유형별 장르 범위(genre_scope)에 속한 장르를 중복 없이 조회한다.
     */
    @Query("SELECT g FROM Genre g WHERE g.genreId IN "
            + "(SELECT s.genreId FROM GenreScope s WHERE s.contentType IN :contentTypes)")
    List<Genre> findAllInScopeOf(@Param("contentTypes") List<ContentType> contentTypes);
}
