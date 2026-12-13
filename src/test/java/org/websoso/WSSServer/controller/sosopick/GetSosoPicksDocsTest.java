package org.websoso.WSSServer.controller.sosopick;

import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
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
import static org.websoso.WSSServer.domain.common.ContentType.NOVEL;
import static org.websoso.WSSServer.domain.common.ContentType.WEBTOON;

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
import org.websoso.WSSServer.controller.SosoPickController;
import org.websoso.WSSServer.dto.sosoPick.SosoPickGetResponse;
import org.websoso.WSSServer.dto.sosoPick.SosoPickNovelGetResponse;
import org.websoso.WSSServer.service.SosoPickService;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /soso-picks}(소소픽)의 작품 유형 파라미터와 응답을 문서화하는 REST Docs 테스트.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(SosoPickController.class)
class GetSosoPicksDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private SosoPickService sosoPickService;

    @BeforeEach
    void setUp() {
        given(sosoPickService.getSosoPick(any())).willReturn(SosoPickGetResponse.of(List.of(
                new SosoPickNovelGetResponse(161190L, "https://image.websoso.kr/novel/161190.jpg", "화산귀환", WEBTOON),
                new SosoPickNovelGetResponse(2699L, "https://image.websoso.kr/novel/2699.jpg", "화산귀환", NOVEL))));
    }

    @DisplayName("작품 유형으로 거른 소소픽 200 응답을 문서화한다")
    @Test
    void documentSosoPicks() throws Exception {
        mockMvc.perform(get("/soso-picks").queryParam("contentTypes", "NOVEL,WEBTOON"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.sosoPicks[0].contentType").value("WEBTOON"))
                .andDo(document("soso-picks-get",
                        resource(ResourceSnippetParameters.builder()
                                .tag("SosoPick")
                                .summary("소소픽")
                                .description("다른 독자들이 최근 서재에 담은 작품을 최대 10개 돌려줍니다."
                                        + " contentTypes를 생략하면 소설만 돌려줍니다. 인증은 선택입니다.")
                                .queryParameters(parameterWithName("contentTypes").optional().type(SimpleType.STRING)
                                        .description("작품 유형. NOVEL(웹소설), WEBTOON(웹툰)을 쉼표로 구분해 보낸다."
                                                + " 생략하면 NOVEL만 조회한다."))
                                .responseSchema(Schema.schema("SosoPickGetResponse"))
                                .responseFields(
                                        fieldWithPath("sosoPicks[]").type(ARRAY).description("소소픽 작품 목록"),
                                        fieldWithPath("sosoPicks[].novelId").type(NUMBER).description("작품 ID"),
                                        fieldWithPath("sosoPicks[].novelImage").type(STRING).description("작품 이미지 URL"),
                                        fieldWithPath("sosoPicks[].title").type(STRING).description("작품 제목"),
                                        fieldWithPath("sosoPicks[].contentType").type(STRING)
                                                .description("작품 유형. NOVEL(웹소설) 또는 WEBTOON(웹툰)"))
                                .build())));

        then(sosoPickService).should().getSosoPick(eq(List.of(NOVEL, WEBTOON)));
    }

    @DisplayName("contentTypes를 생략하면 작품 유형 없이 위임한다")
    @Test
    void delegatesWithoutContentTypesWhenOmitted() throws Exception {
        mockMvc.perform(get("/soso-picks"))
                .andExpect(status().isOk());

        then(sosoPickService).should().getSosoPick(isNull());
    }
}
