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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.websoso.WSSServer.feed.feed.controller.GetFeedsDocsTest.feedInfo;
import static org.websoso.WSSServer.feed.feed.controller.GetFeedsDocsTest.feedInfoPageFields;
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
import org.websoso.WSSServer.dto.novel.NovelGetResponseFeedTab;
import org.websoso.WSSServer.feed.feed.application.FeedFindApplication;
import org.websoso.WSSServer.feed.feed.application.FeedLikeApplication;
import org.websoso.WSSServer.feed.feed.application.FeedManagementApplication;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionSummaryResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /novels/{novelId}/feeds}(작품 상세 피드 탭)의 응답 계약을 REST Docs로 문서화하는 테스트.
 * 카드 구조는 소소피드와 같은 {@code FeedInfo}이므로 필드 서술을 {@link GetFeedsDocsTest}와 공유한다.
 * 작품에 연결된 피드 탭이므로 예시 카드의 작품 ID는 모두 경로의 작품 ID와 같다.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(FeedController.class)
class GetNovelFeedsDocsTest {

    private static final Long USER_ID = 42L;
    private static final Long NOVEL_ID = 7L;
    private static final String NOVEL_TITLE = "전지적 독자 시점";
    private static final String PATH = "/novels/{novelId}/feeds";

    private static final String TAG = "Feed";
    private static final String SUMMARY = "작품 피드 탭 목록 조회";
    private static final Schema RESPONSE_SCHEMA = Schema.schema("NovelGetResponseFeedTab");

    private static final String DESCRIPTION = String.join("\n",
            "작품 상세의 피드 탭 목록을 조회합니다. 경로의 작품에 연결된 피드만 최신순으로 반환하며, 피드 자체의 공개·숨김·차단 정책은 기존과 같습니다.",
            "",
            "인증은 선택입니다. Authorization 헤더 없이 호출하면 비로그인 조회로 처리하고, 토큰을 보냈다면 유효해야 합니다.",
            "생성 명세의 제약: 문서 생성기(restdocs-api-spec)는 operation마다 인증 요구를 하나만 기록하고,",
            "'인증 선택'(security에 빈 요구를 함께 두는 형태)을 표현하지 못합니다. 그래서 이 명세의 security에는 bearerAuthJWT만 보이지만",
            "토큰 없이도 호출할 수 있습니다. Swagger UI에서는 Authorize를 비운 채 호출하면 비로그인 조회입니다. 비로그인 요청 예시는 다음과 같습니다.",
            "",
            "```",
            "curl '{baseUrl}/novels/{novelId}/feeds?lastFeedId=0&size=10'",
            "```",
            "",
            "응답은 [페이지 정보] isLoadable과 [피드 카드] feeds 배열로 나뉩니다. 카드 구조는 소소피드 목록(GET /feeds)과 같습니다.",
            "피드 카드의 collection은 연결한 컬렉션이며 작품 필드와 독립적이어서 함께 내려갈 수 있습니다.",
            "",
            "- collection이 null — 컬렉션을 연결하지 않은 피드입니다.",
            "- collection.isAvailable이 true — collectionId로 기존 컬렉션 상세에 이동하고 collectionName·novelCount를 표시합니다.",
            "- collection.isAvailable이 false — 삭제·비공개됐거나 피드 작성자 또는 조회자와 컬렉션 작성자가 어느 방향이든",
            "  차단 관계인 컬렉션입니다. collectionId를 포함한 나머지 값은 모두 null이며 상세로 이동할 수 없습니다.",
            "  비로그인 조회에도 피드 작성자와 컬렉션 작성자의 차단 관계는 적용합니다.",
            "목록 카드에는 피드 상세의 novelImages가 없습니다.",
            "",
            "생성 명세의 제약: 문서 생성기는 하위 필드가 있는 객체에 nullable을 표시하지 못합니다. 그래서 명세의 collection 객체 스키마에는",
            "nullable이 없지만, 컬렉션을 연결하지 않은 피드의 collection은 실제로 null입니다(필드 설명과 응답 예시 참고).",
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

    @DisplayName("미연결·사용 가능·사용 불가 컬렉션 카드가 섞인 작품 피드 탭 목록(200)을 문서화한다")
    @Test
    void documentGetNovelFeeds() throws Exception {
        given(feedFindApplication.getFeedsByNovel(any(), eq(NOVEL_ID), anyLong(), anyInt()))
                .willReturn(new NovelGetResponseFeedTab(true, List.of(
                        feedInfo(3L, NOVEL_ID, NOVEL_TITLE, null),
                        feedInfo(2L, NOVEL_ID, NOVEL_TITLE,
                                FeedCollectionSummaryResponse.available(31L, "취향 저격 로판", 12)),
                        feedInfo(1L, NOVEL_ID, NOVEL_TITLE, FeedCollectionSummaryResponse.unavailable()))));

        mockMvc.perform(get(PATH, NOVEL_ID)
                        .param("lastFeedId", "0")
                        .param("size", "3")
                        .with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.feeds[0].novelId").value(NOVEL_ID))
                .andExpect(jsonPath("$.feeds[1].novelId").value(NOVEL_ID))
                .andExpect(jsonPath("$.feeds[2].novelId").value(NOVEL_ID))
                .andExpect(jsonPath("$.feeds[0].collection").isEmpty())
                .andExpect(jsonPath("$.feeds[1].collection.collectionId").value(31))
                .andExpect(jsonPath("$.feeds[1].collection.novelImages").doesNotExist())
                .andExpect(jsonPath("$.feeds[2].collection.isAvailable").value(false))
                .andExpect(jsonPath("$.feeds[2].collection.collectionId").isEmpty())
                .andExpect(jsonPath("$.feeds[2].collection.collectionName").isEmpty())
                .andDo(document("novels-feeds-list", resource(ResourceSnippetParameters.builder()
                        .tag(TAG)
                        .summary(SUMMARY)
                        .description(DESCRIPTION)
                        .pathParameters(parameterWithName("novelId").type(SimpleType.INTEGER)
                                .description("피드 탭을 조회할 작품 ID"))
                        .queryParameters(
                                parameterWithName("lastFeedId").type(SimpleType.INTEGER)
                                        .description("직전 페이지의 마지막 피드 ID. 첫 페이지는 0"),
                                parameterWithName("size").type(SimpleType.INTEGER).description("한 번에 가져올 피드 수"))
                        .responseSchema(RESPONSE_SCHEMA)
                        .responseFields(feedInfoPageFields())
                        .build())));

        then(feedFindApplication).should().getFeedsByNovel(any(), eq(NOVEL_ID), eq(0L), eq(3));
    }

    @DisplayName("토큰 없이 요청하면 비로그인 조회로 작품 피드 탭 목록을 반환한다")
    @Test
    void readsNovelFeedsWithoutToken() throws Exception {
        given(feedFindApplication.getFeedsByNovel(isNull(), eq(NOVEL_ID), anyLong(), anyInt()))
                .willReturn(new NovelGetResponseFeedTab(false, List.of(
                        feedInfo(1L, NOVEL_ID, NOVEL_TITLE, FeedCollectionSummaryResponse.unavailable()))));

        mockMvc.perform(get(PATH, NOVEL_ID).param("lastFeedId", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feeds[0].novelId").value(NOVEL_ID))
                .andExpect(jsonPath("$.feeds[0].collection.isAvailable").value(false));

        then(feedFindApplication).should().getFeedsByNovel(isNull(), eq(NOVEL_ID), eq(0L), eq(10));
    }
}
