package org.websoso.WSSServer.feed.feed.controller;

import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.multipart;
import static org.springframework.restdocs.payload.JsonFieldType.ARRAY;
import static org.springframework.restdocs.payload.JsonFieldType.NUMBER;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.snippet.Attributes.key;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.websoso.WSSServer.collection.exception.CustomCollectionError.COLLECTION_NOT_FOUND;
import static org.websoso.WSSServer.exception.error.CustomAuthError.ACCESS_TOKEN_EXPIRED;
import static org.websoso.WSSServer.exception.error.CustomAuthError.INVALID_TOKEN;
import static org.websoso.WSSServer.exception.error.CustomAuthError.WRONG_TOKEN_TYPE;
import static org.websoso.WSSServer.feed.feed.exception.CustomFeedError.PRIVATE_COLLECTION_LINK;
import static org.websoso.WSSServer.support.auth.TestBearerToken.accessToken;
import static org.websoso.WSSServer.support.auth.TestBearerToken.expiredAccessToken;
import static org.websoso.WSSServer.support.auth.TestBearerToken.refreshToken;
import static org.websoso.WSSServer.support.auth.TestBearerToken.tamperedAccessToken;
import static org.websoso.WSSServer.support.docs.ErrorResponseDocumentation.ERROR_RESULT_SCHEMA;
import static org.websoso.WSSServer.support.docs.ErrorResponseDocumentation.errorLine;
import static org.websoso.WSSServer.support.docs.ErrorResponseDocumentation.errorResultFields;
import static org.websoso.WSSServer.support.docs.RequestPreprocessors.withoutRequestBody;
import static org.websoso.WSSServer.user.exception.CustomBlockError.BLOCKED_USER_ACCESS;

import com.epages.restdocs.apispec.ResourceSnippetParameters;
import com.epages.restdocs.apispec.ResourceSnippetParametersBuilder;
import com.epages.restdocs.apispec.Schema;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.websoso.WSSServer.collection.exception.CustomCollectionException;
import org.websoso.WSSServer.feed.feed.application.FeedFindApplication;
import org.websoso.WSSServer.feed.feed.application.FeedLikeApplication;
import org.websoso.WSSServer.feed.feed.application.FeedManagementApplication;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCreateResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedImageCreateRequest;
import org.websoso.WSSServer.feed.feed.exception.CustomFeedException;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.exception.CustomBlockException;
import org.websoso.WSSServer.user.service.UserService;
import org.websoso.common.exception.ICustomError;

/**
 * {@code POST /feeds}의 컬렉션 연결 계약을 REST Docs로 문서화하는 테스트.
 *
 * <p>요청은 {@code feed} JSON 파트와 선택 {@code images} 파일 파트로 이루어진 multipart다. multipart 파트는
 * 필드 서술로 문서화할 수 없으므로 {@code feed} 파트의 필드 계약은 엔드포인트 서술에 적는다.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(FeedController.class)
class PostFeedDocsTest {

    private static final Long USER_ID = 42L;
    private static final Long COLLECTION_ID = 31L;
    private static final String PATH = "/feeds";
    private static final String FEED_JSON = """
            {"feedContent":"이 컬렉션 같이 보세요","novelId":7,"collectionId":31,"isSpoiler":false,"isPublic":true}""";
    private static final String LEGACY_FEED_JSON = """
            {"feedContent":"컬렉션 없이 쓰는 피드","novelId":null,"isSpoiler":false,"isPublic":true}""";

    private static final String NULL_COLLECTION_FEED_JSON = """
            {"feedContent":"컬렉션과 작품을 비운 피드","novelId":null,"collectionId":null,"isSpoiler":false,"isPublic":true}""";

    private static final String TAG = "Feed";
    private static final String SUMMARY = "피드 작성";
    private static final Schema RESPONSE_SCHEMA = Schema.schema("FeedCreateResponse");

    private static final String DESCRIPTION = String.join("\n",
            "Access Token으로 인증한 사용자가 피드를 작성합니다.",
            "",
            "요청은 multipart/form-data입니다. feed 파트는 application/json 본문이고 images 파트는 선택 이미지 파일(최대 5개)입니다.",
            "feed 파트의 필드는 다음과 같습니다.",
            "",
            "- feedContent (string, 필수) — 피드 본문. 공백일 수 없고 2000자를 넘을 수 없습니다.",
            "- novelId (number, 선택) — 연결할 작품 ID. 생략하거나 null이면 작품을 연결하지 않습니다.",
            "- collectionId (number, 선택) — 연결할 컬렉션 ID. 생략하거나 null이면 컬렉션을 연결하지 않습니다.",
            "  작품과 컬렉션은 서로 독립적이어서 둘 다 연결할 수 있습니다. 이 필드가 없는 기존 요청도 그대로 유효합니다.",
            "- isSpoiler (boolean, 필수) — 스포일러 여부",
            "- isPublic (boolean, 필수) — 공개 여부",
            "",
            "컬렉션은 존재하는 공개 컬렉션만 연결할 수 있습니다. 본인 컬렉션이어도 비공개이면 연결할 수 없습니다.",
            "피드 작성자와 컬렉션 작성자가 어느 방향이든 차단 관계이면 연결할 수 없습니다.",
            "연결할 수 없는 컬렉션이면 이미지 업로드와 피드 저장 전에 거부합니다.",
            "",
            "요청 파트 계약은 다음과 같습니다.",
            "",
            "- feed 파트(필수) — 파트 이름 feed, Content-Type application/json. 필드는 위와 같습니다.",
            "- images 파트(선택) — 파트 이름 images. 이미지 파일을 같은 파트 이름으로 0~5개 반복하며, 첫 번째가 썸네일입니다. 이미지가 없으면 파트를 생략합니다.",
            "",
            "생성 명세의 제약: 문서 생성기(restdocs-api-spec)는 multipart 요청 본문을 requestBody로 만들지 않습니다.",
            "그래서 이 명세에는 요청 본문이 없고, Swagger UI의 Try it out에서 Authorize만 입력해서는 이 API를 올바르게 호출할 수 없습니다.",
            "아래 curl 예시처럼 직접 호출합니다. {baseUrl}, {accessToken}, 이미지 경로는 실제 값으로 바꿉니다.",
            "",
            "```",
            "curl -X POST '{baseUrl}/feeds' \\",
            "  -H 'Authorization: Bearer {accessToken}' \\",
            "  -F 'feed={\"feedContent\":\"피드 본문\",\"novelId\":null,\"collectionId\":31,\"isSpoiler\":false,\"isPublic\":true};type=application/json' \\",
            "  -F 'images=@./image1.png;type=image/png'",
            "```",
            "",
            "컬렉션 연결과 인증에 관한 응답은 다음과 같습니다.",
            "",
            "- 201 Created — 성공.",
            errorLine(ACCESS_TOKEN_EXPIRED),
            errorLine(INVALID_TOKEN) + " (헤더 형식 오류 또는 누락을 포함합니다.)",
            errorLine(WRONG_TOKEN_TYPE),
            errorLine(PRIVATE_COLLECTION_LINK) + " (본인 컬렉션이어도 비공개이면 반환합니다.)",
            errorLine(BLOCKED_USER_ACCESS) + " (피드 작성자와 컬렉션 작성자가 어느 방향이든 차단 관계일 때 반환합니다.)",
            errorLine(COLLECTION_NOT_FOUND),
            "",
            "401은 상태 코드만으로 원인을 구분할 수 없습니다. 각 응답의 Examples에서 코드별 본문 확인이 필요합니다.");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private FeedManagementApplication feedManagementApplication;

    @MockitoBean
    private FeedFindApplication feedFindApplication;

    @MockitoBean
    private FeedLikeApplication feedLikeApplication;

    @BeforeEach
    void setUp() {
        given(userService.getUserOrException(USER_ID)).willReturn(mock(User.class));
        given(feedManagementApplication.create(any(), any(), any()))
                .willReturn(new FeedCreateResponse(0, List.of()));
    }

    @DisplayName("작품과 공개 컬렉션을 함께 연결한 피드 작성 성공(201) 응답을 문서화한다")
    @Test
    void documentCreateWithCollection() throws Exception {
        mockMvc.perform(createRequest(FEED_JSON).with(accessToken(USER_ID)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.imagesCount").value(0))
                .andDo(document("feeds-create",
                        resource(feed()
                                .responseSchema(RESPONSE_SCHEMA)
                                .responseFields(
                                        fieldWithPath("imagesCount").type(NUMBER).description("저장한 이미지 수"),
                                        fieldWithPath("imageUrls").type(ARRAY)
                                                .attributes(key("itemsType").value("string"))
                                                .description("저장한 이미지 URL. 순서대로 첫 번째가 썸네일이다."))
                                .build())));

        then(feedManagementApplication).should().create(any(), argThat(request ->
                COLLECTION_ID.equals(request.collectionId()) && Long.valueOf(7L).equals(request.novelId())), any());
    }

    @DisplayName("collectionId가 없는 기존 요청은 컬렉션 없이 그대로 작성한다")
    @Test
    void createsLegacyRequestWithoutCollection() throws Exception {
        mockMvc.perform(createRequest(LEGACY_FEED_JSON).with(accessToken(USER_ID)))
                .andExpect(status().isCreated());

        then(feedManagementApplication).should().create(any(), argThat(request -> request.collectionId() == null),
                any());
    }

    @DisplayName("collectionId를 명시적으로 null로 보내면 생략과 같이 처리한다")
    @Test
    void createsExplicitNullCollection() throws Exception {
        mockMvc.perform(createRequest(NULL_COLLECTION_FEED_JSON).with(accessToken(USER_ID)))
                .andExpect(status().isCreated());

        then(feedManagementApplication).should().create(any(),
                argThat(request -> request.collectionId() == null && request.novelId() == null), any());
    }

    @DisplayName("images 파트로 보낸 파일을 순서대로 전달한다")
    @Test
    void createsWithImagesPart() throws Exception {
        mockMvc.perform(createRequest(FEED_JSON)
                        .file(new MockMultipartFile("images", "1.png", "image/png", new byte[]{1}))
                        .file(new MockMultipartFile("images", "2.png", "image/png", new byte[]{2}))
                        .with(accessToken(USER_ID)))
                .andExpect(status().isCreated());

        then(feedManagementApplication).should().create(any(), any(),
                argThat((FeedImageCreateRequest images) -> images.images().size() == 2
                        && "1.png".equals(images.images().get(0).getOriginalFilename())));
    }

    @DisplayName("만료된 Access Token 요청의 401 AUTH-000 응답을 문서화한다")
    @Test
    void documentCreateWithExpiredAccessToken() throws Exception {
        documentError(createRequest(FEED_JSON).with(expiredAccessToken(USER_ID)), ACCESS_TOKEN_EXPIRED,
                "feeds-create-access-token-expired");
    }

    /**
     * 생성기는 같은 경로·메서드 문서 중 처음 읽은 문서의 인증 요구만 명세에 남긴다. 읽는 순서는 파일 시스템 순회 순서라
     * 정해져 있지 않으므로, 인증이 필요한 이 API의 문서는 모두 Bearer 헤더가 있는 요청으로 만든다.
     * 헤더가 없는 요청은 아래 {@link #rejectCreateWithoutToken}에서 문서화 없이 확인한다.
     */
    @DisplayName("위조된 Access Token 요청의 401 AUTH-001 응답을 문서화한다")
    @Test
    void documentCreateWithInvalidToken() throws Exception {
        documentError(createRequest(FEED_JSON).with(tamperedAccessToken(USER_ID)), INVALID_TOKEN, "feeds-create-invalid-token");
    }

    @DisplayName("Authorization 헤더 없이 요청하면 401 AUTH-001이다")
    @Test
    void rejectCreateWithoutToken() throws Exception {
        mockMvc.perform(createRequest(FEED_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(INVALID_TOKEN.getCode()))
                .andExpect(jsonPath("$.message").value(INVALID_TOKEN.getDescription()));
    }

    @DisplayName("Refresh Token으로 인증한 요청의 401 AUTH-003 응답을 문서화한다")
    @Test
    void documentCreateWithWrongTokenType() throws Exception {
        documentError(createRequest(FEED_JSON).with(refreshToken(USER_ID)), WRONG_TOKEN_TYPE,
                "feeds-create-wrong-token-type");
    }

    @DisplayName("비공개 컬렉션 연결 요청의 400 FEED-006 응답을 문서화한다")
    @Test
    void documentCreateWithPrivateCollection() throws Exception {
        givenCreateThrows(new CustomFeedException(PRIVATE_COLLECTION_LINK, "private"));

        documentCreateError(PRIVATE_COLLECTION_LINK, "feeds-create-private-collection");
    }

    @DisplayName("차단 관계인 작성자의 컬렉션 연결 요청의 403 BLOCK-007 응답을 문서화한다")
    @Test
    void documentCreateWithBlockedCollection() throws Exception {
        givenCreateThrows(new CustomBlockException(BLOCKED_USER_ACCESS, "blocked"));

        documentCreateError(BLOCKED_USER_ACCESS, "feeds-create-blocked-collection");
    }

    @DisplayName("존재하지 않는 컬렉션 연결 요청의 404 COLLECTION-001 응답을 문서화한다")
    @Test
    void documentCreateWithUnknownCollection() throws Exception {
        givenCreateThrows(new CustomCollectionException(COLLECTION_NOT_FOUND, "not found"));

        documentCreateError(COLLECTION_NOT_FOUND, "feeds-create-collection-not-found");
    }

    private void givenCreateThrows(RuntimeException exception) {
        given(feedManagementApplication.create(any(), any(), any())).willThrow(exception);
    }

    private void documentCreateError(ICustomError error, String documentIdentifier) throws Exception {
        documentError(createRequest(FEED_JSON).with(accessToken(USER_ID)), error, documentIdentifier);
    }

    private void documentError(MockMultipartHttpServletRequestBuilder request, ICustomError error,
                                   String documentIdentifier) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().is(error.getStatusCode().value()))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(error.getCode()))
                .andExpect(jsonPath("$.message").value(error.getDescription()))
                .andDo(document(documentIdentifier,
                        withoutRequestBody(),
                        resource(feed()
                                .responseSchema(ERROR_RESULT_SCHEMA)
                                .responseFields(errorResultFields())
                                .build())));
    }

    private ResourceSnippetParametersBuilder feed() {
        return ResourceSnippetParameters.builder()
                .tag(TAG)
                .summary(SUMMARY)
                .description(DESCRIPTION);
    }

    private MockMultipartHttpServletRequestBuilder createRequest(String feedJson) {
        return multipart(PATH)
                .file(new MockMultipartFile("feed", "", APPLICATION_JSON.toString(), feedJson.getBytes(UTF_8)));
    }
}
