package org.websoso.WSSServer.controller.novel;

import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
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
import org.websoso.WSSServer.dto.novel.FilteredNovelsResponse;
import org.websoso.WSSServer.dto.novel.NovelSummaryResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /novels/filtered}(상세 탐색)의 작품 유형 파라미터와 응답을 문서화하는 REST Docs 테스트.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(NovelController.class)
class GetFilteredNovelsDocsTest {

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
        given(searchNovelApplication.getFilteredNovels(any(), any(), any(), any(), any(), any(), any(), any(),
                anyInt(), anyInt())).willReturn(filteredNovels());
    }

    @DisplayName("작품 유형으로 거른 상세 탐색 200 응답을 문서화한다")
    @Test
    void documentFilteredNovels() throws Exception {
        mockMvc.perform(get("/novels/filtered")
                        .queryParam("genres", "action")
                        .queryParam("contentTypes", "WEBTOON")
                        .queryParam("page", "0")
                        .queryParam("size", "20")
                        .with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.novels[0].contentType").value("WEBTOON"))
                .andDo(document("novels-filtered-get",
                        resource(ResourceSnippetParameters.builder()
                                .tag("Novel")
                                .summary("상세 탐색")
                                .description("장르·연재 상태·별점·키워드·판매처·작품 유형으로 작품을 인기순으로 찾습니다."
                                        + " contentTypes를 생략하면 웹툰을 모르는 기존 앱을 위해 소설만 조회합니다."
                                        + " 작품 유형을 고르지 않은 상태에서 전체를 보여주려면 NOVEL,WEBTOON을 보냅니다.")
                                .queryParameters(
                                        parameterWithName("genres").optional().type(SimpleType.STRING)
                                                .description("장르 이름(genreName). 여러 개는 쉼표로 구분한다."),
                                        parameterWithName("isCompleted").optional().type(SimpleType.BOOLEAN)
                                                .description("완결 여부"),
                                        parameterWithName("novelRating").optional().type(SimpleType.NUMBER)
                                                .description("(사용 중단) 최소 별점"),
                                        parameterWithName("novelRatingStart").optional().type(SimpleType.NUMBER)
                                                .defaultValue(0.0).description("별점 범위 시작"),
                                        parameterWithName("novelRatingEnd").optional().type(SimpleType.NUMBER)
                                                .defaultValue(5.0).description("별점 범위 끝"),
                                        parameterWithName("keywordIds").optional().type(SimpleType.STRING)
                                                .description("키워드 ID. 여러 개는 쉼표로 구분한다."),
                                        parameterWithName("platformNames").optional().type(SimpleType.STRING)
                                                .description("판매처 이름. 여러 개는 쉼표로 구분한다."),
                                        parameterWithName("contentTypes").optional().type(SimpleType.STRING)
                                                .description("작품 유형. NOVEL(웹소설), WEBTOON(웹툰)을 쉼표로 구분해 보낸다."
                                                        + " 생략하면 NOVEL만 조회한다."),
                                        parameterWithName("page").type(SimpleType.INTEGER).description("페이지. 0부터 시작"),
                                        parameterWithName("size").type(SimpleType.INTEGER).description("페이지 크기"))
                                .responseSchema(Schema.schema("FilteredNovelsResponse"))
                                .responseFields(
                                        fieldWithPath("resultCount").type(NUMBER).description("조건에 맞는 전체 작품 수"),
                                        fieldWithPath("isLoadable").type(BOOLEAN).description("다음 페이지가 있는지 여부"),
                                        fieldWithPath("novels[]").type(ARRAY).description("이번 페이지의 작품 목록"),
                                        fieldWithPath("novels[].novelId").type(NUMBER).description("작품 ID"),
                                        fieldWithPath("novels[].novelImage").type(STRING).description("작품 이미지 URL"),
                                        fieldWithPath("novels[].title").type(STRING).description("작품 제목"),
                                        fieldWithPath("novels[].author").type(STRING).description("작가명"),
                                        fieldWithPath("novels[].interestCount").type(NUMBER).description("관심 등록 수"),
                                        fieldWithPath("novels[].novelRating").type(NUMBER).description("평균 별점"),
                                        fieldWithPath("novels[].novelRatingCount").type(NUMBER)
                                                .description("별점을 남긴 사용자 수"),
                                        fieldWithPath("novels[].contentType").type(STRING)
                                                .description("작품 유형. NOVEL(웹소설) 또는 WEBTOON(웹툰)"))
                                .build())));

        then(searchNovelApplication).should().getFilteredNovels(eq(List.of("action")), isNull(), isNull(), isNull(),
                eq(0.0f), eq(5.0f), isNull(), eq(List.of(WEBTOON)), eq(0), eq(20));
    }

    // 기존 앱은 작품 유형을 보내지 않는다. 유형 없이 위임해 애플리케이션이 소설만 조회하게 한다.
    @DisplayName("contentTypes를 생략하면 작품 유형 없이 위임한다")
    @Test
    void delegatesWithoutContentTypesWhenOmitted() throws Exception {
        mockMvc.perform(get("/novels/filtered")
                        .queryParam("page", "0")
                        .queryParam("size", "20")
                        .with(accessToken(USER_ID)))
                .andExpect(status().isOk());

        then(searchNovelApplication).should().getFilteredNovels(isNull(), isNull(), isNull(), isNull(),
                eq(0.0f), eq(5.0f), isNull(), isNull(), eq(0), eq(20));
    }

    private FilteredNovelsResponse filteredNovels() {
        return FilteredNovelsResponse.of(List.of(new NovelSummaryResponse(
                159899L, "https://image.websoso.kr/novel/159899.jpg", "폭풍의 전학생", "글: 작가 / 그림: 작가",
                3L, 4.5f, 2L, WEBTOON)), 1964L, true);
    }
}
