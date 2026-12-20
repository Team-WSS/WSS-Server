package org.websoso.WSSServer.controller.novel;

import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.payload.JsonFieldType.ARRAY;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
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
import org.websoso.WSSServer.dto.novel.AutocompleteKeywordsResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /novels/autocomplete}(검색어 자동완성)의 작품 유형 파라미터를 문서화하는 REST Docs 테스트.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(NovelController.class)
class GetNovelAutocompleteDocsTest {

    private static final String QUERY = "화산귀환";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private SearchNovelApplication searchNovelApplication;

    @BeforeEach
    void setUp() {
        given(searchNovelApplication.autocompleteKeywords(anyString(), anyInt(), any()))
                .willReturn(new AutocompleteKeywordsResponse(List.of("화산귀환")));
    }

    @DisplayName("작품 유형으로 거른 자동완성 200 응답을 문서화한다")
    @Test
    void documentAutocomplete() throws Exception {
        mockMvc.perform(get("/novels/autocomplete")
                        .queryParam("query", QUERY)
                        .queryParam("contentType", "WEBTOON"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.keywords[0]").value("화산귀환"))
                .andDo(document("novels-autocomplete-get",
                        resource(ResourceSnippetParameters.builder()
                                .tag("Novel")
                                .summary("검색어 자동완성")
                                .description("제목에 검색어가 들어간 작품의 제목을 인기순으로 돌려줍니다."
                                        + " contentType을 생략하면 소설 제목만 돌려줍니다.")
                                .queryParameters(
                                        parameterWithName("query").type(SimpleType.STRING).description("검색어"),
                                        parameterWithName("size").optional().type(SimpleType.INTEGER)
                                                .defaultValue(10).description("최대 개수"),
                                        parameterWithName("contentType").optional().type(SimpleType.STRING)
                                                .description("작품 유형. NOVEL(웹소설), WEBTOON(웹툰), ALL(전체) 중 하나를 보낸다."
                                                        + " 생략하면 NOVEL만 조회한다."))
                                .responseSchema(Schema.schema("AutocompleteKeywordsResponse"))
                                .responseFields(fieldWithPath("keywords[]").type(ARRAY).description("작품 제목 목록"))
                                .build())));

        then(searchNovelApplication).should().autocompleteKeywords(eq(QUERY), eq(10), eq(List.of(WEBTOON)));
    }

    @DisplayName("contentType을 생략하면 작품 유형 없이 위임한다")
    @Test
    void delegatesWithoutContentTypesWhenOmitted() throws Exception {
        mockMvc.perform(get("/novels/autocomplete").queryParam("query", QUERY))
                .andExpect(status().isOk());

        then(searchNovelApplication).should().autocompleteKeywords(eq(QUERY), eq(10), isNull());
    }
}
