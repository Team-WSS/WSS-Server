package org.websoso.WSSServer.service;

import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.dto.sosoPick.SosoPickGetResponse;
import org.websoso.WSSServer.dto.sosoPick.SosoPickNovelGetResponse;
import org.websoso.WSSServer.novel.repository.NovelRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class SosoPickService {

    private static final int SOSO_PICK_SIZE = 10;

    private final NovelRepository novelRepository;

    /**
     * 다른 독자들이 최근 서재에 담은 작품을 조회한다. 작품 유형을 보내지 않으면 소설만 조회한다.
     */
    @Transactional(readOnly = true)
    public SosoPickGetResponse getSosoPick(List<ContentType> contentTypes) {
        Pageable pageable = PageRequest.of(0, SOSO_PICK_SIZE);
        List<SosoPickNovelGetResponse> sosoPickNovels = novelRepository
                .findSosoPick(ContentType.orNovelOnly(contentTypes), pageable).stream()
                .map(SosoPickNovelGetResponse::of).collect(Collectors.toList());
        return SosoPickGetResponse.of(sosoPickNovels);
    }

}
