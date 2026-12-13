package org.websoso.WSSServer.user.controller;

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
import static org.websoso.WSSServer.domain.common.ContentType.NOVEL;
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
import org.websoso.WSSServer.dto.userNovel.UserGenrePreferenceGetResponse;
import org.websoso.WSSServer.dto.userNovel.UserGenrePreferencesGetResponse;
import org.websoso.WSSServer.library.service.UserNovelService;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /users/{userId}/preferences/genres}(마이페이지 장르 취향)의 작품 유형 파라미터를 문서화하는 REST Docs 테스트.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(UserController.class)
class GetUserGenrePreferencesDocsTest {

    private static final long VISITOR_ID = 42L;
    private static final long OWNER_ID = 10034L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserNovelService userNovelService;

    @BeforeEach
    void setUp() {
        given(userService.getUserOrException(VISITOR_ID)).willReturn(mock(User.class));
        given(userNovelService.getUserGenrePreferences(any(), eq(OWNER_ID), any())).willReturn(
                UserGenrePreferencesGetResponse.of(List.of(
                        new UserGenrePreferenceGetResponse("romance", "/icGenre/romance", 8L),
                        new UserGenrePreferenceGetResponse("action", "/icGenre/action", 2L),
                        new UserGenrePreferenceGetResponse("fantasy", "/icGenre/fantasy", 0L))));
    }

    @DisplayName("작품 유형 범위로 집계한 장르 취향 200 응답을 문서화한다")
    @Test
    void documentGenrePreferences() throws Exception {
        mockMvc.perform(get("/users/{userId}/preferences/genres", OWNER_ID)
                        .queryParam("contentTypes", "NOVEL,WEBTOON")
                        .with(accessToken(VISITOR_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.genrePreferences[1].genreName").value("action"))
                .andDo(document("users-preferences-genres-get",
                        resource(ResourceSnippetParameters.builder()
                                .tag("User")
                                .summary("마이페이지 장르 취향 조회")
                                .description("서재에 담은 작품의 장르별 개수를 많은 순으로 돌려줍니다. 0개인 장르도 포함합니다."
                                        + " contentTypes를 보내면 해당 작품 유형에서 쓰는 장르(genre_scope) 기준으로 응답하고,"
                                        + " 웹툰 신규 장르(액션·일상·개그·스포츠·GL)는 같은 개수일 때 기존 장르 뒤에 둡니다."
                                        + " 생략하면 기존 앱이 아는 소설 장르 9개만 응답합니다.")
                                .pathParameters(parameterWithName("userId").description("서재 소유자 사용자 ID"))
                                .queryParameters(parameterWithName("contentTypes").optional().type(SimpleType.STRING)
                                        .description("작품 유형. NOVEL(웹소설), WEBTOON(웹툰)을 쉼표로 구분해 보낸다."
                                                + " 생략하면 기존 소설 장르 9개만 응답한다."))
                                .responseSchema(Schema.schema("UserGenrePreferencesGetResponse"))
                                .responseFields(
                                        fieldWithPath("genrePreferences[]").type(ARRAY).description("장르별 취향 목록"),
                                        fieldWithPath("genrePreferences[].genreName").type(STRING).description("장르 이름"),
                                        fieldWithPath("genrePreferences[].genreImage").type(STRING).description("장르 이미지 경로"),
                                        fieldWithPath("genrePreferences[].genreCount").type(NUMBER)
                                                .description("서재에 담은 해당 장르 작품 수"))
                                .build())));

        then(userNovelService).should().getUserGenrePreferences(any(User.class), eq(OWNER_ID),
                eq(List.of(NOVEL, WEBTOON)));
    }

    @DisplayName("contentTypes를 생략하면 작품 유형 없이 위임한다")
    @Test
    void delegatesWithoutContentTypesWhenOmitted() throws Exception {
        mockMvc.perform(get("/users/{userId}/preferences/genres", OWNER_ID).with(accessToken(VISITOR_ID)))
                .andExpect(status().isOk());

        then(userNovelService).should().getUserGenrePreferences(any(User.class), eq(OWNER_ID), isNull());
    }
}
