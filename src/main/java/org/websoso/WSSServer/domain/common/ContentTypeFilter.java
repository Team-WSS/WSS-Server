package org.websoso.WSSServer.domain.common;

import java.util.List;

/**
 * 작품 조회 요청의 작품 유형 필터. DB 작품 유형({@link ContentType})에 전체(ALL)를 더한 요청 전용 값이다.
 */
public enum ContentTypeFilter {

    NOVEL(List.of(ContentType.NOVEL)),
    WEBTOON(List.of(ContentType.WEBTOON)),
    ALL(List.of(ContentType.NOVEL, ContentType.WEBTOON));

    private final List<ContentType> contentTypes;

    ContentTypeFilter(List<ContentType> contentTypes) {
        this.contentTypes = contentTypes;
    }

    /**
     * 필터를 조회할 작품 유형 목록으로 바꾼다. 파라미터를 보내지 않았으면 null을 돌려줘 각 API의 기본값을 따르게 한다.
     */
    public static List<ContentType> toContentTypes(ContentTypeFilter filter) {
        return filter == null ? null : filter.contentTypes;
    }
}
