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
import static org.springframework.restdocs.payload.JsonFieldType.OBJECT;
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
import org.websoso.WSSServer.feed.feed.controller.dto.FeedInfo;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedsGetResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /feeds}(소소피드)의 연결 컬렉션 응답 계약을 REST Docs로 문서화하는 테스트.
 * 한 페이지에 미연결·사용 가능·사용 불가 카드를 함께 담아 세 상태를 한 예시로 보여 준다.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(FeedController.class)
class GetFeedsDocsTest {

    private static final Long USER_ID = 42L;
    private static final String PATH = "/feeds";

    private static final String TAG = "Feed";
    private static final String SUMMARY = "소소피드 목록 조회";
    private static final Schema RESPONSE_SCHEMA = Schema.schema("FeedsGetResponse");

    private static final String DESCRIPTION = String.join("\n",
            "소소피드 목록을 조회합니다. 비로그인 조회도 가능하며 피드 자체의 공개·차단 정책은 기존과 같습니다.",
            "",
            "인증은 선택입니다. Authorization 헤더 없이 호출하면 비로그인 조회로 처리하고, 토큰을 보냈다면 유효해야 합니다.",
            "생성 명세의 제약: 문서 생성기(restdocs-api-spec)는 operation마다 인증 요구를 하나만 기록하고,",
            "'인증 선택'(security에 빈 요구를 함께 두는 형태)을 표현하지 못합니다. 그래서 이 명세의 security에는 bearerAuthJWT만 보이지만",
            "토큰 없이도 호출할 수 있습니다. Swagger UI에서는 Authorize를 비운 채 호출하면 비로그인 조회입니다. 비로그인 요청 예시는 다음과 같습니다.",
            "",
            "```",
            "curl '{baseUrl}/feeds?lastFeedId=0&size=10&feedsOption=ALL'",
            "```",
            "",
            "응답은 [페이지 정보] isLoadable과 [피드 카드] feeds 배열로 나뉩니다.",
            "피드 카드의 collection은 연결한 컬렉션이며, 작품 필드와 독립적이어서 둘 다 내려갈 수 있습니다.",
            "같은 구조를 작품 상세의 피드 탭(GET /novels/{novelId}/feeds) 카드도 함께 씁니다.",
            "",
            "- collection이 null — 컬렉션을 연결하지 않은 피드입니다.",
            "- collection.isAvailable이 true — collectionId로 기존 컬렉션 상세에 이동하고 collectionName·novelCount를 표시합니다.",
            "- collection.isAvailable이 false — 삭제·비공개됐거나 피드 작성자 또는 조회자와 컬렉션 작성자가 어느 방향이든",
            "  차단 관계인 컬렉션입니다. collectionId를 포함한 나머지 값은 모두 null이며 상세로 이동할 수 없습니다.",
            "  비로그인 조회에도 피드 작성자와 컬렉션 작성자의 차단 관계는 적용합니다.",
            "",
            "연결 컬렉션 정보는 페이지 단위로 한 번에 읽으므로 피드 수만큼 추가 조회가 생기지 않습니다.",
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

    @DisplayName("미연결·사용 가능·사용 불가 컬렉션 카드가 섞인 소소피드 목록(200)을 문서화한다")
    @Test
    void documentGetFeeds() throws Exception {
        given(feedFindApplication.getFeeds(any(), anyLong(), anyInt(), any())).willReturn(new FeedsGetResponse(true,
                List.of(
                        feedInfo(3L, 7L, "전지적 독자 시점", null),
                        feedInfo(2L, 7L, "전지적 독자 시점",
                                FeedCollectionSummaryResponse.available(31L, "취향 저격 로판", 12)),
                        feedInfo(1L, null, null, FeedCollectionSummaryResponse.unavailable()))));

        mockMvc.perform(get(PATH)
                        .param("lastFeedId", "0")
                        .param("size", "3")
                        .param("feedsOption", "ALL")
                        .with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.feeds[0].collection").isEmpty())
                .andExpect(jsonPath("$.feeds[1].novelId").value(7))
                .andExpect(jsonPath("$.feeds[1].collection.collectionId").value(31))
                .andExpect(jsonPath("$.feeds[2].collection.isAvailable").value(false))
                .andExpect(jsonPath("$.feeds[2].collection.collectionId").isEmpty())
                .andExpect(jsonPath("$.feeds[2].collection.collectionName").isEmpty())
                .andDo(document("feeds-list", resource(ResourceSnippetParameters.builder()
                        .tag(TAG)
                        .summary(SUMMARY)
                        .description(DESCRIPTION)
                        .queryParameters(
                                parameterWithName("lastFeedId").type(SimpleType.INTEGER)
                                        .description("직전 페이지의 마지막 피드 ID. 첫 페이지는 0"),
                                parameterWithName("size").type(SimpleType.INTEGER).description("한 번에 가져올 피드 수"),
                                parameterWithName("feedsOption").type(SimpleType.STRING).optional().defaultValue("ALL")
                                        .description("ALL이면 전체, RECOMMENDED면 추천 피드"))
                        .responseSchema(RESPONSE_SCHEMA)
                        .responseFields(feedInfoPageFields())
                        .build())));
    }

    @DisplayName("토큰 없이 요청하면 비로그인 조회로 목록을 반환한다")
    @Test
    void readsFeedsWithoutToken() throws Exception {
        given(feedFindApplication.getFeeds(isNull(), anyLong(), anyInt(), any())).willReturn(new FeedsGetResponse(false,
                List.of(feedInfo(1L, null, null, FeedCollectionSummaryResponse.unavailable()))));

        mockMvc.perform(get(PATH).param("lastFeedId", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feeds[0].isMyFeed").value(false))
                .andExpect(jsonPath("$.feeds[0].collection.isAvailable").value(false));

        then(feedFindApplication).should().getFeeds(isNull(), eq(0L), eq(10), any());
    }

    static FeedInfo feedInfo(Long feedId, Long novelId, String title, FeedCollectionSummaryResponse collection) {
        return new FeedInfo(feedId, 7L, "웹소소", "https://image.websoso/avatar/1.png", "3일 전", "피드 본문",
                3, false, 2, novelId, title, novelId == null ? null : 120, novelId == null ? null : 4.5f, false, false,
                false, true, null, 0, novelId == null ? null : "fantasy", null, null, collection);
    }

    static List<FieldDescriptor> feedCollectionSummaryFields(String prefix) {
        return List.of(
                fieldWithPath(prefix + "collection").type(OBJECT).optional()
                        .description("[컬렉션] 연결한 컬렉션. 연결하지 않았으면 null"),
                fieldWithPath(prefix + "collection.isAvailable").type(BOOLEAN).optional()
                        .description("[컬렉션] 사용 가능 여부. false면 삭제·비공개·차단으로 찾을 수 없는 컬렉션이며 나머지 값은 모두 null"),
                fieldWithPath(prefix + "collection.collectionId").type(NUMBER).optional()
                        .description("[컬렉션] 컬렉션 상세로 이동할 ID. 사용할 수 없으면 null"),
                fieldWithPath(prefix + "collection.collectionName").type(STRING).optional()
                        .description("[컬렉션] 컬렉션 제목. 사용할 수 없으면 null"),
                fieldWithPath(prefix + "collection.novelCount").type(NUMBER).optional()
                        .description("[컬렉션] 컬렉션에 담긴 작품 수. 사용할 수 없으면 null"));
    }

    /**
     * 소소피드와 작품 피드 탭이 함께 쓰는 응답({@code isLoadable} + {@code FeedInfo} 카드 배열)의 필드 서술.
     */
    static List<FieldDescriptor> feedInfoPageFields() {
        List<FieldDescriptor> fields = new ArrayList<>(List.of(
                fieldWithPath("isLoadable").type(BOOLEAN).description("[페이지 정보] 다음 페이지가 있는지"),
                fieldWithPath("feeds").type(ARRAY).description("[피드 카드] 피드 목록"),
                fieldWithPath("feeds[].feedId").type(NUMBER).description("[피드 카드] 피드 ID"),
                fieldWithPath("feeds[].userId").type(NUMBER).description("[피드 카드] 작성자 ID"),
                fieldWithPath("feeds[].nickname").type(STRING).description("[피드 카드] 작성자 닉네임"),
                fieldWithPath("feeds[].avatarImage").type(STRING).description("[피드 카드] 작성자 아바타 이미지"),
                fieldWithPath("feeds[].createdDate").type(STRING).description("[피드 카드] 작성 시각(상대 시간 표기)"),
                fieldWithPath("feeds[].feedContent").type(STRING).description("[피드 카드] 피드 본문"),
                fieldWithPath("feeds[].likeCount").type(NUMBER).description("[피드 카드] 좋아요 수"),
                fieldWithPath("feeds[].isLiked").type(BOOLEAN).description("[피드 카드] 조회자가 좋아요를 눌렀는지"),
                fieldWithPath("feeds[].commentCount").type(NUMBER).description("[피드 카드] 댓글 수"),
                fieldWithPath("feeds[].novelId").type(NUMBER).optional().description("[작품] 연결한 작품 ID. 없으면 null"),
                fieldWithPath("feeds[].title").type(STRING).optional().description("[작품] 작품 제목"),
                fieldWithPath("feeds[].novelRatingCount").type(NUMBER).optional().description("[작품] 평가 수"),
                fieldWithPath("feeds[].novelRating").type(NUMBER).optional().description("[작품] 평균 평점"),
                fieldWithPath("feeds[].isSpoiler").type(BOOLEAN).description("[피드 카드] 스포일러 여부"),
                fieldWithPath("feeds[].isModified").type(BOOLEAN).description("[피드 카드] 수정 여부"),
                fieldWithPath("feeds[].isMyFeed").type(BOOLEAN).description("[피드 카드] 조회자 본인의 피드인지"),
                fieldWithPath("feeds[].isPublic").type(BOOLEAN).description("[피드 카드] 공개 여부"),
                fieldWithPath("feeds[].thumbnailUrl").type(STRING).optional().description("[피드 카드] 썸네일 이미지"),
                fieldWithPath("feeds[].imageCount").type(NUMBER).description("[피드 카드] 이미지 수"),
                fieldWithPath("feeds[].genreName").type(STRING).optional().description("[작품] 작품 장르"),
                fieldWithPath("feeds[].userNovelRating").type(NUMBER).optional().description("[작품] 조회자의 작품 평점"),
                fieldWithPath("feeds[].feedWriterNovelRating").type(NUMBER).optional()
                        .description("[작품] 피드 작성자의 작품 평점")));
        fields.addAll(feedCollectionSummaryFields("feeds[]."));
        return fields;
    }
}
