package org.websoso.WSSServer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.websoso.WSSServer.domain.common.ContentType.NOVEL;
import static org.websoso.WSSServer.domain.common.ContentType.WEBTOON;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.websoso.WSSServer.dto.sosoPick.SosoPickGetResponse;
import org.websoso.WSSServer.dto.sosoPick.SosoPickNovelGetResponse;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.repository.NovelRepository;

@ExtendWith(MockitoExtension.class)
class SosoPickServiceTest {

    @InjectMocks
    private SosoPickService sosoPickService;

    @Mock
    private NovelRepository novelRepository;

    @DisplayName("작품 유형을 보내지 않으면 소설만 소소픽으로 조회한다")
    @Test
    void picksNovelsOnlyWhenContentTypesAreOmitted() {
        given(novelRepository.findSosoPick(List.of(NOVEL), PageRequest.of(0, 10))).willReturn(new PageImpl<>(List.of()));

        SosoPickGetResponse response = sosoPickService.getSosoPick(null);

        assertThat(response.sosoPicks()).isEmpty();
    }

    @DisplayName("웹툰을 요청하면 요청한 유형으로 조회하고 작품 유형을 응답에 담는다")
    @Test
    void picksRequestedContentTypes() {
        Novel webtoon = mock(Novel.class);
        given(webtoon.getContentType()).willReturn(WEBTOON);
        given(novelRepository.findSosoPick(List.of(NOVEL, WEBTOON), PageRequest.of(0, 10)))
                .willReturn(new PageImpl<>(List.of(webtoon)));

        SosoPickGetResponse response = sosoPickService.getSosoPick(List.of(NOVEL, WEBTOON));

        assertThat(response.sosoPicks()).extracting(SosoPickNovelGetResponse::contentType).containsExactly(WEBTOON);
    }
}
