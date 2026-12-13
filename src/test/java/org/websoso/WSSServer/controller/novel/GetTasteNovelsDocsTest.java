package org.websoso.WSSServer.controller.novel;

import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.payload.JsonFieldType.ARRAY;
import static org.springframework.restdocs.payload.JsonFieldType.NUMBER;
import static org.springframework.restdocs.payload.JsonFieldType.STRING;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.websoso.WSSServer.domain.common.ContentType.WEBTOON;
import static org.websoso.WSSServer.support.auth.TestBearerToken.accessToken;

import com.epages.restdocs.apispec.ResourceSnippetParameters;
import com.epages.restdocs.apispec.Schema;
import com.epages.restdocs.apispec.SimpleType;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.websoso.WSSServer.application.SearchNovelApplication;
import org.websoso.WSSServer.controller.NovelController;
import org.websoso.WSSServer.dto.userNovel.TasteNovelGetResponse;
import org.websoso.WSSServer.dto.userNovel.TasteNovelsGetResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /novels/taste}(홈 취향 추천)의 작품 유형 파라미터와 응답을 문서화하는 REST Docs 테스트.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(NovelController.class)
class GetTasteNovelsDocsTest {

    private static final long USER_ID = 42L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private SearchNovelApplication searchNovelApplication;

    @BeforeEach
    void setUp() {
        given(userService.getUserOrException(USER_ID)).willReturn(mock(User.class));
        given(searchNovelApplication.getTasteNovels(any(), any())).willReturn(new TasteNovelsGetResponse(List.of(
                new TasteNovelGetResponse(161190L, "화산귀환", "ARCHE / LICO / 비가",
                        "https://image.websoso.kr/novel/161190.jpg", 12L, 4.6f, 5L, WEBTOON))));
    }

    @DisplayName("작품 유형으로 거른 취향 추천 200 응답을 문서화한다")
    @Test
    void documentTasteNovels() throws Exception {
        mockMvc.perform(get("/novels/taste").queryParam("contentType", "WEBTOON").with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.tasteNovels[0].contentType").value("WEBTOON"))
                .andDo(document("novels-taste-get",
                        resource(ResourceSnippetParameters.builder()
                                .tag("Novel")
                                .summary("취향 추천 작품")
                                .description("로그인 사용자의 선호 장르로 최근 서재에 담긴 작품을 최대 10개 추천합니다."
                                        + " contentType을 생략하면 소설만 추천합니다.")
                                .queryParameters(parameterWithName("contentType").optional().type(SimpleType.STRING)
                                        .description("작품 유형. NOVEL(웹소설), WEBTOON(웹툰), ALL(전체) 중 하나를 보낸다."
                                                + " 생략하면 NOVEL만 조회한다."))
                                .responseSchema(Schema.schema("TasteNovelsGetResponse"))
                                .responseFields(
                                        fieldWithPath("tasteNovels[]").type(ARRAY).description("추천 작품 목록"),
                                        fieldWithPath("tasteNovels[].novelId").type(NUMBER).description("작품 ID"),
                                        fieldWithPath("tasteNovels[].title").type(STRING).description("작품 제목"),
                                        fieldWithPath("tasteNovels[].author").type(STRING).description("작가명"),
                                        fieldWithPath("tasteNovels[].novelImage").type(STRING).description("작품 이미지 URL"),
                                        fieldWithPath("tasteNovels[].interestCount").type(NUMBER).description("관심 등록 수"),
                                        fieldWithPath("tasteNovels[].novelRating").type(NUMBER).description("평균 별점"),
                                        fieldWithPath("tasteNovels[].novelRatingCount").type(NUMBER)
                                                .description("별점을 남긴 사용자 수"),
                                        fieldWithPath("tasteNovels[].contentType").type(STRING)
                                                .description("작품 유형. NOVEL(웹소설) 또는 WEBTOON(웹툰)"))
                                .build())));

        then(searchNovelApplication).should().getTasteNovels(any(User.class), eq(List.of(WEBTOON)));
    }

    @DisplayName("contentType을 생략하면 작품 유형 없이 위임한다")
    @Test
    void delegatesWithoutContentTypesWhenOmitted() throws Exception {
        mockMvc.perform(get("/novels/taste").with(accessToken(USER_ID)))
                .andExpect(status().isOk());

        then(searchNovelApplication).should().getTasteNovels(any(User.class), isNull());
    }
}
