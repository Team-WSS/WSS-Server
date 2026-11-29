package org.websoso.WSSServer.feed.feed.controller;

import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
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
import static org.websoso.WSSServer.support.auth.TestBearerToken.accessToken;

import com.epages.restdocs.apispec.ResourceSnippetParameters;
import com.epages.restdocs.apispec.SimpleType;
import com.epages.restdocs.apispec.Schema;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.websoso.WSSServer.feed.feed.application.FeedFindApplication;
import org.websoso.WSSServer.feed.feed.application.FeedLikeApplication;
import org.websoso.WSSServer.feed.feed.application.FeedManagementApplication;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionSummaryResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.UserFeedGetResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.UserFeedsGetResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /users/{userId}/feeds}(내 피드·사용자 피드)의 연결 컬렉션 응답 계약을 REST Docs로 문서화하는 테스트.
 * 한 페이지에 미연결·사용 가능·사용 불가 카드를 함께 담아 세 상태를 한 예시로 보여 준다.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(FeedController.class)
class GetUserFeedsDocsTest {

    private static final Long USER_ID = 42L;
    private static final String PATH = "/users/{userId}/feeds";

    private static final String TAG = "Feed";
    private static final String SUMMARY = "사용자 피드 목록 조회";
    private static final Schema RESPONSE_SCHEMA = Schema.schema("UserFeedsGetResponse");

    private static final String DESCRIPTION = String.join("\n",
            "사용자가 작성한 피드 목록(내 피드)을 조회합니다. 비로그인 조회도 가능하며 기존 공개·차단 정책은 같습니다.",
            "",
            "인증은 선택입니다. Authorization 헤더 없이 호출하면 비로그인 조회로 처리하고, 토큰을 보냈다면 유효해야 합니다.",
            "생성 명세의 제약: 문서 생성기(restdocs-api-spec)는 operation마다 인증 요구를 하나만 기록하고,",
            "'인증 선택'(security에 빈 요구를 함께 두는 형태)을 표현하지 못합니다. 그래서 이 명세의 security에는 bearerAuthJWT만 보이지만",
            "토큰 없이도 호출할 수 있습니다. Swagger UI에서는 Authorize를 비운 채 호출하면 비로그인 조회입니다. 비로그인 요청 예시는 다음과 같습니다.",
            "",
            "```",
            "curl '{baseUrl}/users/{userId}/feeds?lastFeedId=0&size=10&genreNames=etc'",
            "```",
            "",
            "응답은 [페이지 정보] isLoadable·feedsCount와 [피드 카드] feeds 배열로 나뉩니다.",
            "피드 카드의 collection은 연결한 컬렉션이며 작품 필드와 독립적이어서 둘 다 내려갈 수 있습니다.",
            "구조와 의미는 소소피드 목록(GET /feeds)의 collection과 같습니다.",
            "",
            "- collection이 null — 컬렉션을 연결하지 않은 피드입니다.",
            "- collection.isAvailable이 true — collectionId로 기존 컬렉션 상세에 이동하고 collectionName·novelCount를 표시합니다.",
            "- collection.isAvailable이 false — 삭제·비공개됐거나 피드 작성자 또는 조회자와 컬렉션 작성자가 어느 방향이든",
            "  차단 관계인 컬렉션입니다. collectionId를 포함한 나머지 값은 모두 null이며 상세로 이동할 수 없습니다.",
            "",
            "생성 명세의 제약: 문서 생성기는 하위 필드가 있는 객체에 nullable을 표시하지 못합니다. 그래서 명세의 collection 객체 스키마에는",
            "nullable이 없지만, 컬렉션을 연결하지 않은 피드의 collection은 실제로 null입니다(필드 설명과 응답 예시 참고).",
            "",
            "genreNames의 etc(그 외)는 작품을 연결하지 않은 피드입니다. 컬렉션만 연결한 피드도 etc에 포함됩니다.",
            "",
            "- 200 OK — 성공.");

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
    }

    @DisplayName("미연결·사용 가능·사용 불가 컬렉션 카드가 섞인 사용자 피드 목록(200)을 문서화한다")
    @Test
    void documentGetUserFeeds() throws Exception {
        given(feedFindApplication.getUserFeeds(any(), eq(USER_ID), anyLong(), anyInt(), any(), any(), any(), any()))
                .willReturn(new UserFeedsGetResponse(false, 3L, List.of(
                        userFeed(3L, 7L, "전지적 독자 시점", null),
                        userFeed(2L, 7L, "전지적 독자 시점",
                                FeedCollectionSummaryResponse.available(31L, "취향 저격 로판", 12)),
                        userFeed(1L, null, null, FeedCollectionSummaryResponse.unavailable()))));

        mockMvc.perform(get(PATH, USER_ID)
                        .param("lastFeedId", "0")
                        .param("size", "3")
                        .param("genreNames", "fantasy", "etc")
                        .param("sortCriteria", "RECENT")
                        .with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.feeds[0].collection").isEmpty())
                .andExpect(jsonPath("$.feeds[1].novelId").value(7))
                .andExpect(jsonPath("$.feeds[1].collection.collectionId").value(31))
                .andExpect(jsonPath("$.feeds[2].collection.isAvailable").value(false))
                .andExpect(jsonPath("$.feeds[2].collection.collectionId").isEmpty())
                .andDo(document("users-feeds-list", resource(ResourceSnippetParameters.builder()
                        .tag(TAG)
                        .summary(SUMMARY)
                        .description(DESCRIPTION)
                        .pathParameters(parameterWithName("userId").type(SimpleType.INTEGER)
                                .description("피드 작성자 ID"))
                        .queryParameters(
                                parameterWithName("lastFeedId").type(SimpleType.INTEGER)
                                        .description("직전 페이지의 마지막 피드 ID. 첫 페이지는 0"),
                                parameterWithName("size").type(SimpleType.INTEGER).description("한 번에 가져올 피드 수"),
                                parameterWithName("isVisible").type(SimpleType.BOOLEAN).optional()
                                        .description("공개 피드 포함 여부"),
                                parameterWithName("isUnVisible").type(SimpleType.BOOLEAN).optional()
                                        .description("비공개 피드 포함 여부"),
                                parameterWithName("genreNames").type(SimpleType.STRING).optional()
                                        .description("장르 필터. etc는 작품을 연결하지 않은 피드(컬렉션만 연결한 피드 포함)"),
                                parameterWithName("sortCriteria").type(SimpleType.STRING).optional()
                                        .description("RECENT(최신순) 또는 OLD(오래된순)"))
                        .responseSchema(RESPONSE_SCHEMA)
                        .responseFields(responseFields())
                        .build())));
    }

    @DisplayName("토큰 없이 요청하면 비로그인 조회로 사용자 피드 목록을 반환한다")
    @Test
    void readsUserFeedsWithoutToken() throws Exception {
        given(feedFindApplication.getUserFeeds(isNull(), eq(USER_ID), anyLong(), anyInt(), any(), any(), any(), any()))
                .willReturn(new UserFeedsGetResponse(false, 1L,
                        List.of(userFeed(1L, null, null, FeedCollectionSummaryResponse.unavailable()))));

        mockMvc.perform(get(PATH, USER_ID).param("lastFeedId", "0").param("size", "10").param("genreNames", "etc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feeds[0].collection.isAvailable").value(false));

        then(feedFindApplication).should()
                .getUserFeeds(isNull(), eq(USER_ID), eq(0L), eq(10), any(), any(), any(), any());
    }

    private UserFeedGetResponse userFeed(Long feedId, Long novelId, String title,
                                         FeedCollectionSummaryResponse collection) {
        return new UserFeedGetResponse(feedId, "피드 본문", "3일 전", false, false, false, 3, 2, novelId, title,
                novelId == null ? null : 4.5f, novelId == null ? null : 120L, true, novelId == null ? null : "fantasy",
                null, null, 0, null, collection);
    }

    private List<FieldDescriptor> responseFields() {
        List<FieldDescriptor> fields = new ArrayList<>(List.of(
                fieldWithPath("isLoadable").type(BOOLEAN).description("[페이지 정보] 다음 페이지가 있는지"),
                fieldWithPath("feedsCount").type(NUMBER).description("[페이지 정보] 조건에 맞는 전체 피드 수. 이번 페이지 개수가 아니다"),
                fieldWithPath("feeds").type(ARRAY).description("[피드 카드] 피드 목록"),
                fieldWithPath("feeds[].feedId").type(NUMBER).description("[피드 카드] 피드 ID"),
                fieldWithPath("feeds[].feedContent").type(STRING).description("[피드 카드] 피드 본문"),
                fieldWithPath("feeds[].createdDate").type(STRING).description("[피드 카드] 작성 시각(상대 시간 표기)"),
                fieldWithPath("feeds[].isSpoiler").type(BOOLEAN).description("[피드 카드] 스포일러 여부"),
                fieldWithPath("feeds[].isModified").type(BOOLEAN).description("[피드 카드] 수정 여부"),
                fieldWithPath("feeds[].isLiked").type(BOOLEAN).description("[피드 카드] 조회자가 좋아요를 눌렀는지"),
                fieldWithPath("feeds[].likeCount").type(NUMBER).description("[피드 카드] 좋아요 수"),
                fieldWithPath("feeds[].commentCount").type(NUMBER).description("[피드 카드] 댓글 수"),
                fieldWithPath("feeds[].novelId").type(NUMBER).optional().description("[작품] 연결한 작품 ID. 없으면 null"),
                fieldWithPath("feeds[].title").type(STRING).optional().description("[작품] 작품 제목"),
                fieldWithPath("feeds[].novelRating").type(NUMBER).optional().description("[작품] 평균 평점"),
                fieldWithPath("feeds[].novelRatingCount").type(NUMBER).optional().description("[작품] 평가 수"),
                fieldWithPath("feeds[].isPublic").type(BOOLEAN).description("[피드 카드] 공개 여부"),
                fieldWithPath("feeds[].genre").type(STRING).optional().description("[작품] 작품 장르"),
                fieldWithPath("feeds[].userNovelRating").type(NUMBER).optional().description("[작품] 조회자의 작품 평점"),
                fieldWithPath("feeds[].thumbnailUrl").type(STRING).optional().description("[피드 카드] 썸네일 이미지"),
                fieldWithPath("feeds[].imageCount").type(NUMBER).description("[피드 카드] 이미지 수"),
                fieldWithPath("feeds[].feedWriterNovelRating").type(NUMBER).optional()
                        .description("[작품] 피드 작성자의 작품 평점")));
        fields.addAll(GetFeedsDocsTest.feedCollectionSummaryFields("feeds[]."));
        return fields;
    }
}
