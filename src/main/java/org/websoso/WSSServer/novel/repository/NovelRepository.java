package org.websoso.WSSServer.novel.repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.novel.domain.Novel;

@Repository
public interface NovelRepository extends JpaRepository<Novel, Long>, NovelCustomRepository {

    /**
     * 최근 서재에 담긴 순서로 요청한 작품 유형의 작품을 조회한다 (소소픽).
     */
    @Query("SELECT n FROM Novel n JOIN UserNovel un ON n.novelId = un.novel.novelId " +
            "WHERE n.contentType IN :contentTypes " +
            "GROUP BY n.novelId " +
            "ORDER BY MAX(un.createdDate) DESC")
    Page<Novel> findSosoPick(@Param("contentTypes") List<ContentType> contentTypes, Pageable pageable);

    /**
     * 주어진 작품 ID 중 요청한 작품 유형에 해당하는 ID만 조회한다.
     */
    @Query("SELECT n.novelId FROM Novel n WHERE n.novelId IN :novelIds AND n.contentType IN :contentTypes")
    List<Long> findNovelIdsByContentTypes(@Param("novelIds") List<Long> novelIds,
                                          @Param("contentTypes") List<ContentType> contentTypes);

}
