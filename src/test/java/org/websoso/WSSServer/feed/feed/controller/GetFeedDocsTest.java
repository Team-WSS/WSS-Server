package org.websoso.WSSServer.feed.feed.controller;

import static com.epages.restdocs.apispec.ResourceDocumentation.parameterWithName;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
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
import static org.springframework.restdocs.snippet.Attributes.key;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.websoso.WSSServer.support.auth.TestBearerToken.accessToken;

import com.epages.restdocs.apispec.ResourceSnippetParameters;
import com.epages.restdocs.apispec.ResourceSnippetParametersBuilder;
import com.epages.restdocs.apispec.Schema;
import com.epages.restdocs.apispec.SimpleType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.restdocs.constraints.Constraint;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.restdocs.snippet.Attributes;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.feed.feed.application.FeedFindApplication;
import org.websoso.WSSServer.feed.feed.application.FeedLikeApplication;
import org.websoso.WSSServer.feed.feed.application.FeedManagementApplication;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedCollectionDetailResponse;
import org.websoso.WSSServer.feed.feed.controller.dto.FeedGetResponse;
import org.websoso.WSSServer.support.auth.AuthenticatedControllerTest;
import org.websoso.WSSServer.user.domain.User;
import org.websoso.WSSServer.user.service.UserService;

/**
 * {@code GET /feeds/{feedId}}의 연결 컬렉션 응답 계약을 REST Docs로 문서화하는 테스트.
 * 미연결·사용 가능·사용 불가 세 상태를 각각 성공 응답 예시로 남긴다.
 */
@AutoConfigureRestDocs
@AuthenticatedControllerTest(FeedController.class)
class GetFeedDocsTest {

    private static final Long USER_ID = 42L;
    private static final Long FEED_ID = 5L;
    private static final Long COLLECTION_ID = 31L;
    private static final String PATH = "/feeds/{feedId}";

    private static final String SIZE_CONSTRAINT = "javax.validation.constraints.Size";

    private static final String TAG = "Feed";
    private static final String SUMMARY = "피드 상세 조회";
    private static final Schema RESPONSE_SCHEMA = Schema.schema("FeedGetResponse");

    private static final String DESCRIPTION = String.join("\n",
            "피드 상세를 조회합니다. 피드 자체의 접근·차단 정책은 기존과 같습니다.",
            "",
            "collection은 피드에 연결한 컬렉션입니다. 작품(novelId 등 기존 필드)과 독립적이어서 둘 다 내려갈 수 있으며,",
            "둘 다 있으면 작품을 위에, 컬렉션을 아래에 표시합니다. 세 가지 상태를 구분합니다.",
            "",
            "- collection이 null — 컬렉션을 연결하지 않은 피드입니다.",
            "- collection.isAvailable이 true — 사용할 수 있는 컬렉션입니다. collectionId로 기존 컬렉션 상세에 이동합니다.",
            "  collectionName·collectionDescription·novelCount와 novelImages를 함께 줍니다.",
            "  novelImages는 컬렉션에 저장된 표시 순서 앞에서부터 최대 5개 작품의 이미지 URL입니다(컬렉션 목록 미리보기와 같은 규칙).",
            "  대표 작품을 따로 앞에 두지 않으며, 작품이 5개보다 적으면 실제 개수만 담습니다. novelCount는 전체 작품 수입니다.",
            "- collection.isAvailable이 false — 연결했지만 지금은 사용할 수 없는 컬렉션입니다('해당 컬렉션을 찾을 수 없어요').",
            "  컬렉션이 삭제·비공개됐거나, 피드 작성자 또는 조회자와 컬렉션 작성자가 어느 방향이든 차단 관계인 경우입니다.",
            "  이때 collectionId를 포함한 나머지 값은 모두 null이며 컬렉션 상세로 이동할 수 없습니다.",
            "",
            "생성 명세의 제약: 문서 생성기는 하위 필드가 있는 객체에 nullable을 표시하지 못합니다. 그래서 명세의 collection 객체 스키마에는",
            "nullable이 없지만, 컬렉션을 연결하지 않은 피드의 collection은 실제로 null입니다(필드 설명과 응답 예시 참고).",
            "novelImages 배열은 최대 5개이며 명세의 maxItems로도 표시합니다.",
            "",
            "사용 가능 여부는 요청 시점의 공개·삭제·차단 상태로 판단합니다. 비공개 컬렉션은 소유자가 보더라도 사용할 수 없습니다.",
            "",
            "Try it out으로 호출하려면 상단 Authorize에 실제 Access Token을 입력해야 합니다.",
            "",
            "- 200 OK — 성공. 미연결·사용 가능·사용 불가 예시를 Examples에서 고를 수 있습니다.");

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

    @DisplayName("작품과 사용 가능한 컬렉션을 함께 연결한 피드 상세(200)를 문서화한다")
    @Test
    void documentGetFeedWithAvailableCollection() throws Exception {
        givenFeed(FeedCollectionDetailResponse.available(COLLECTION_ID, "취향 저격 로판", "여주가 강한 로맨스 판타지 모음",
                12, List.of(
                        "https://image.websoso/novel/11.png",
                        "https://image.websoso/novel/12.png",
                        "https://image.websoso/novel/13.png",
                        "https://image.websoso/novel/14.png",
                        "https://image.websoso/novel/15.png")));

        mockMvc.perform(get(PATH, FEED_ID).with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.novelId").value(7))
                .andExpect(jsonPath("$.novelContentType").value("NOVEL"))
                .andExpect(jsonPath("$.collection.isAvailable").value(true))
                .andExpect(jsonPath("$.collection.collectionId").value(COLLECTION_ID))
                .andExpect(jsonPath("$.collection.novelCount").value(12))
                .andExpect(jsonPath("$.collection.novelImages.length()").value(5))
                .andExpect(jsonPath("$.collection.novelImages[0]").value("https://image.websoso/novel/11.png"))
                .andExpect(jsonPath("$.collection.coverImage").doesNotExist())
                .andDo(document("feeds-get", resource(feed().build())));
    }

    @DisplayName("사용할 수 없는 컬렉션을 연결한 피드 상세(200)는 컬렉션 값과 ID를 숨긴다")
    @Test
    void documentGetFeedWithUnavailableCollection() throws Exception {
        givenFeed(FeedCollectionDetailResponse.unavailable());

        mockMvc.perform(get(PATH, FEED_ID).with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedContent").value("이 컬렉션 같이 보세요"))
                .andExpect(jsonPath("$.collection.isAvailable").value(false))
                .andExpect(jsonPath("$.collection.collectionId").isEmpty())
                .andExpect(jsonPath("$.collection.collectionName").isEmpty())
                .andExpect(jsonPath("$.collection.collectionDescription").isEmpty())
                .andExpect(jsonPath("$.collection.novelCount").isEmpty())
                .andExpect(jsonPath("$.collection.novelImages").isEmpty())
                .andDo(document("feeds-get-unavailable-collection", resource(feed().build())));
    }

    @DisplayName("컬렉션을 연결하지 않은 피드 상세(200)는 collection이 null이다")
    @Test
    void documentGetFeedWithoutCollection() throws Exception {
        givenFeed(null);

        mockMvc.perform(get(PATH, FEED_ID).with(accessToken(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection").isEmpty())
                .andDo(document("feeds-get-without-collection", resource(feed().build())));
    }

    private void givenFeed(FeedCollectionDetailResponse collection) {
        given(feedFindApplication.getFeedById(any(), eq(FEED_ID))).willReturn(new FeedGetResponse(
                7L, "웹소소", "https://image.websoso/avatar/1.png", FEED_ID, "3일 전", "이 컬렉션 같이 보세요",
                3, false, 2, 7L, "전지적 독자 시점", 120, 4.5f, false, false, false, true,
                List.of("https://image.websoso/feed/1.png"), "https://image.websoso/novel/7.png", "fantasy", "싱숑",
                4.0f, "작품 소개", ContentType.NOVEL, collection));
    }

    private ResourceSnippetParametersBuilder feed() {
        return ResourceSnippetParameters.builder()
                .tag(TAG)
                .summary(SUMMARY)
                .description(DESCRIPTION)
                .pathParameters(parameterWithName("feedId").type(SimpleType.INTEGER).description("조회할 피드 ID"))
                .responseSchema(RESPONSE_SCHEMA)
                .responseFields(responseFields());
    }

    private List<FieldDescriptor> responseFields() {
        return List.of(
                fieldWithPath("userId").type(NUMBER).description("피드 작성자 ID"),
                fieldWithPath("nickname").type(STRING).description("피드 작성자 닉네임"),
                fieldWithPath("avatarImage").type(STRING).description("피드 작성자 아바타 이미지"),
                fieldWithPath("feedId").type(NUMBER).description("피드 ID"),
                fieldWithPath("createdDate").type(STRING).description("작성 시각(상대 시간 표기)"),
                fieldWithPath("feedContent").type(STRING).description("피드 본문"),
                fieldWithPath("likeCount").type(NUMBER).description("좋아요 수"),
                fieldWithPath("isLiked").type(BOOLEAN).description("조회자가 좋아요를 눌렀는지"),
                fieldWithPath("commentCount").type(NUMBER).description("조회자 기준 보이는 댓글 수"),
                fieldWithPath("novelId").type(NUMBER).optional().description("[작품] 연결한 작품 ID. 없으면 null"),
                fieldWithPath("title").type(STRING).optional().description("[작품] 작품 제목"),
                fieldWithPath("novelRatingCount").type(NUMBER).optional().description("[작품] 평가 수"),
                fieldWithPath("novelRating").type(NUMBER).optional().description("[작품] 평균 평점"),
                fieldWithPath("isSpoiler").type(BOOLEAN).description("스포일러 여부"),
                fieldWithPath("isModified").type(BOOLEAN).description("수정 여부"),
                fieldWithPath("isMyFeed").type(BOOLEAN).description("조회자 본인의 피드인지"),
                fieldWithPath("isPublic").type(BOOLEAN).description("공개 여부"),
                fieldWithPath("images").type(ARRAY).attributes(key("itemsType").value("string"))
                        .description("피드 이미지 URL"),
                fieldWithPath("novelThumbnailImage").type(STRING).optional().description("[작품] 작품 이미지"),
                fieldWithPath("novelGenre").type(STRING).optional().description("[작품] 작품 장르"),
                fieldWithPath("novelAuthor").type(STRING).optional().description("[작품] 작가"),
                fieldWithPath("feedWriterNovelRating").type(NUMBER).optional().description("[작품] 피드 작성자의 작품 평점"),
                fieldWithPath("novelDescription").type(STRING).optional().description("[작품] 작품 소개"),
                fieldWithPath("novelContentType").type(STRING).optional()
                        .description("[작품] 작품 유형. NOVEL(웹소설) 또는 WEBTOON(웹툰). 연결한 작품이 없으면 null"),
                fieldWithPath("collection").type(OBJECT).optional()
                        .description("[컬렉션] 연결한 컬렉션. 연결하지 않았으면 null"),
                fieldWithPath("collection.isAvailable").type(BOOLEAN).optional()
                        .description("[컬렉션] 사용 가능 여부. false면 삭제·비공개·차단으로 찾을 수 없는 컬렉션이며 나머지 값은 모두 null"),
                fieldWithPath("collection.collectionId").type(NUMBER).optional()
                        .description("[컬렉션] 컬렉션 상세로 이동할 ID. 사용할 수 없으면 null"),
                fieldWithPath("collection.collectionName").type(STRING).optional()
                        .description("[컬렉션] 컬렉션 제목. 사용할 수 없으면 null"),
                fieldWithPath("collection.collectionDescription").type(STRING).optional()
                        .description("[컬렉션] 컬렉션 설명. 설명이 없거나 사용할 수 없으면 null"),
                fieldWithPath("collection.novelCount").type(NUMBER).optional()
                        .description("[컬렉션] 컬렉션에 담긴 작품 수. 사용할 수 없으면 null"),
                fieldWithPath("collection.novelImages").type(ARRAY).optional()
                        .attributes(key("itemsType").value("string"), maxItems(5))
                        .description("[컬렉션] 표시 순서 앞에서부터 최대 5개 작품의 이미지 URL. 작품이 5개보다 적으면 실제 개수만 담는다. "
                                + "대표 작품을 따로 앞에 두지 않는다. 사용할 수 없으면 null"));
    }

    /**
     * 배열 최대 개수를 명세의 maxItems로 남긴다. restdocs-api-spec 0.20.2는 필드 속성 validationConstraints의
     * Size 제약에서 maxItems를 만들고, 제약 이름은 javax.validation.constraints.Size만 인식한다.
     * 응답 DTO에 검증 애너테이션을 붙이지 않고 문서 메타데이터로만 남긴다.
     */
    private static Attributes.Attribute maxItems(int max) {
        return key("validationConstraints").value(List.of(new Constraint(SIZE_CONSTRAINT, Map.of("max", max))));
    }
}
