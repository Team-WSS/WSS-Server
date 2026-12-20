package org.websoso.WSSServer.dto.sosoPick;

import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.novel.domain.Novel;

public record SosoPickNovelGetResponse(
        Long novelId,
        String novelImage,
        String title,
        ContentType contentType
) {
    // 소소픽 작품 카드 응답(작품 유형 포함)을 만든다.
    public static SosoPickNovelGetResponse of(Novel novel) {
        return new SosoPickNovelGetResponse(
                novel.getNovelId(),
                novel.getNovelImage(),
                novel.getTitle(),
                novel.getContentType()
        );
    }
}
