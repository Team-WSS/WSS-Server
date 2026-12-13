package org.websoso.WSSServer.controller.novel;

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
import static org.springframework.restdocs.payload.JsonFieldType.BOOLEAN;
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
import org.websoso.WSSServer.application.SearchNovelApplication;
import org.websoso.WSSServer.controller.NovelController;
import org.websoso.WSSServer.dto.popularNovel.PopularNovelGetResponse;
import org.websoso.WSSServer.dto.popularNovel.PopularNovelsGetResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /novels/popular}(홈 오늘의 발견)의 작품 유형 파라미터와 응답을 문서화하는 REST Docs 테스트.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(NovelController.class)
class GetPopularNovelsDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private SearchNovelApplication searchNovelApplication;

    @BeforeEach
    void setUp() {
        given(searchNovelApplication.getTodayPopularNovels(any(), any(), any())).willReturn(
                new PopularNovelsGetResponse(List.of(new PopularNovelGetResponse(
                        161190L, "화산귀환", "https://image.websoso.kr/novel/161190.jpg",
                        "https://image.websoso.kr/avatar/1.png", "웹소소", "매화검법이 최고예요",
                        List.of("회귀", "무협"), "ARCHE / LICO / 비가", "wuxia", "대 화산파 13대 제자 청명.",
                        false, WEBTOON))));
    }

    @DisplayName("작품 유형으로 거른 오늘의 발견 200 응답을 문서화한다")
    @Test
    void documentPopularNovels() throws Exception {
        mockMvc.perform(get("/novels/popular").queryParam("contentTypes", "NOVEL,WEBTOON"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.popularNovels[0].contentType").value("WEBTOON"))
                .andDo(document("novels-popular-get",
                        resource(ResourceSnippetParameters.builder()
                                .tag("Novel")
                                .summary("오늘의 발견")
                                .description("인기 작품을 최대 10개 무작위로 돌려줍니다. 인기 작품 중 요청한 작품 유형만 남긴 뒤 고릅니다."
                                        + " contentTypes를 생략하면 소설만 돌려줍니다. 인증은 선택입니다.")
                                .queryParameters(
                                        parameterWithName("keywordSize").optional().type(SimpleType.INTEGER)
                                                .defaultValue(2).description("작품마다 돌려줄 키워드 수"),
                                        parameterWithName("contentTypes").optional().type(SimpleType.STRING)
                                                .description("작품 유형. NOVEL(웹소설), WEBTOON(웹툰)을 쉼표로 구분해 보낸다."
                                                        + " 생략하면 NOVEL만 조회한다."))
                                .responseSchema(Schema.schema("PopularNovelsGetResponse"))
                                .responseFields(
                                        fieldWithPath("popularNovels[]").type(ARRAY).description("오늘의 발견 작품 목록"),
                                        fieldWithPath("popularNovels[].novelId").type(NUMBER).description("작품 ID"),
                                        fieldWithPath("popularNovels[].title").type(STRING).description("작품 제목"),
                                        fieldWithPath("popularNovels[].novelImage").type(STRING).description("작품 이미지 URL"),
                                        fieldWithPath("popularNovels[].avatarImage").type(STRING).optional()
                                                .description("대표 피드 작성자 아바타. 대표 피드가 없으면 null"),
                                        fieldWithPath("popularNovels[].nickname").type(STRING).optional()
                                                .description("대표 피드 작성자 닉네임. 대표 피드가 없으면 null"),
                                        fieldWithPath("popularNovels[].feedContent").type(STRING)
                                                .description("대표 피드 내용. 대표 피드가 없으면 작품 소개"),
                                        fieldWithPath("popularNovels[].keywords[]").type(ARRAY).description("많이 선택된 키워드"),
                                        fieldWithPath("popularNovels[].author").type(STRING).description("작가명"),
                                        fieldWithPath("popularNovels[].genreName").type(STRING).description("대표 장르 이름"),
                                        fieldWithPath("popularNovels[].novelDescription").type(STRING).description("작품 소개"),
                                        fieldWithPath("popularNovels[].isNovelCompleted").type(BOOLEAN).description("완결 여부"),
                                        fieldWithPath("popularNovels[].contentType").type(STRING)
                                                .description("작품 유형. NOVEL(웹소설) 또는 WEBTOON(웹툰)"))
                                .build())));

        then(searchNovelApplication).should().getTodayPopularNovels(isNull(), eq(2), eq(List.of(NOVEL, WEBTOON)));
    }

    @DisplayName("contentTypes를 생략하면 작품 유형 없이 위임한다")
    @Test
    void delegatesWithoutContentTypesWhenOmitted() throws Exception {
        mockMvc.perform(get("/novels/popular"))
                .andExpect(status().isOk());

        then(searchNovelApplication).should().getTodayPopularNovels(isNull(), eq(2), isNull());
    }
}
