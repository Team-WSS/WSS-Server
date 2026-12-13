package org.websoso.WSSServer.domain.common;

import java.util.List;

/**
 * 작품 유형. DB {@code novel.content_type}, {@code genre_scope.content_type} 값과 같다.
 */
public enum ContentType {

    NOVEL,
    WEBTOON;

    /**
     * 요청한 작품 유형을 중복 없이 정리하고, 유형을 보내지 않으면 소설만 반환한다.
     * TODO: 출시된 앱은 웹툰 장르를 모르면 홈·작품 상세 매핑이 실패하므로 파라미터가 없으면 소설만 내려준다.
     *  웹툰을 모르는 앱 버전이 강제 업데이트로 사라지면 기본값을 전체 유형으로 바꿀지 검토한다 (#663).
     */
    public static List<ContentType> orNovelOnly(List<ContentType> contentTypes) {
        if (contentTypes == null || contentTypes.isEmpty()) {
            return List.of(NOVEL);
        }
        return contentTypes.stream().distinct().toList();
    }
}
