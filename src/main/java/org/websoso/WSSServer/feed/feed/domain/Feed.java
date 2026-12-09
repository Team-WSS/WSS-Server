package org.websoso.WSSServer.feed.feed.domain;

import static jakarta.persistence.CascadeType.ALL;
import static jakarta.persistence.GenerationType.IDENTITY;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;
import org.websoso.WSSServer.feed.comment.domain.Comment;
import org.websoso.WSSServer.feed.report.domain.ReportedFeed;
import org.websoso.WSSServer.user.domain.User;

@Getter
@DynamicInsert
@DynamicUpdate
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Feed {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    @Column(nullable = false)
    private Long feedId;

    @Column(columnDefinition = "Boolean default false", nullable = false)
    private Boolean isHidden;

    @Column(columnDefinition = "varchar(2000)", nullable = false)
    private String feedContent;

    @Column
    private Long novelId;

    /**
     * 연결한 컬렉션 식별자. 컬렉션 콘텐츠를 복사해 두지 않고 식별자만 남긴다.
     * 컬렉션이 삭제돼도 피드는 남아야 하므로 컬렉션 삭제를 막는 외래 키를 두지 않는다.
     * 값이 있는데 컬렉션이 없으면 미연결이 아니라 "한때 연결했던 컬렉션"이다.
     */
    @Column
    private Long collectionId;

    @Column(nullable = false)
    private Boolean isSpoiler;

    @Column(columnDefinition = "Boolean default true", nullable = false)
    private Boolean isPublic;

    @Column(nullable = false)
    private LocalDateTime createdDate;

    @Column(nullable = false)
    private LocalDateTime modifiedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToMany(mappedBy = "feed", fetch = FetchType.LAZY)
    private List<Like> likes = new ArrayList<>();

    @OneToMany(mappedBy = "feed", fetch = FetchType.LAZY)
    private List<Comment> comments = new ArrayList<>();

    @OneToMany(cascade = ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    @JoinColumn(name = "feed_id")
    @OrderBy("sequence ASC")
    private List<FeedImage> images = new ArrayList<>();

    @OneToMany(mappedBy = "feed", cascade = ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    private List<ReportedFeed> reportedFeeds = new ArrayList<>();

    private Feed(String feedContent, Long novelId, Long collectionId, Boolean isSpoiler, Boolean isPublic, User user,
                 List<FeedImage> images) {
        this.feedContent = feedContent;
        this.novelId = novelId;
        this.collectionId = collectionId;
        this.isSpoiler = isSpoiler;
        this.isPublic = isPublic;
        this.user = user;
        this.images = images;
        this.createdDate = LocalDateTime.now();
        this.modifiedDate = this.createdDate;
    }

    public static Feed create(String feedContent, Long novelId, Boolean isSpoiler, Boolean isPublic, User user, List<FeedImage> images) {
        return create(feedContent, novelId, null, isSpoiler, isPublic, user, images);
    }

    public static Feed create(String feedContent, Long novelId, Long collectionId, Boolean isSpoiler, Boolean isPublic,
                              User user, List<FeedImage> images) {
        return new Feed(feedContent, novelId, collectionId, isSpoiler, isPublic, user, images);
    }

    public void updateFeed(String feedContent, Boolean isSpoiler, Boolean isPublic, Long novelId, Long collectionId,
                           List<FeedImage> images) {
        this.feedContent = feedContent;
        this.isSpoiler = isSpoiler;
        this.isPublic = isPublic;
        this.novelId = novelId;
        this.collectionId = collectionId;
        this.images.clear();
        this.images.addAll(images);
        this.modifiedDate = LocalDateTime.now();
    }

    public boolean isNovelChanged(Long novelId) {
        return !Objects.equals(this.novelId, novelId);
    }

    /**
     * 같은 컬렉션을 그대로 유지하는 수정은 연결 변경이 아니다. 연결 이후 컬렉션이 비공개·삭제되거나
     * 차단 관계가 생겨도 본문은 계속 수정할 수 있어야 하므로, 이 경우에는 연결 검증을 다시 하지 않는다.
     */
    public boolean isCollectionChanged(Long collectionId) {
        return !Objects.equals(this.collectionId, collectionId);
    }

    public void hideFeed() {
        this.isHidden = true;
    }

    public void markSpoiler() {
        this.isSpoiler = true;
    }

    public Long getWriterId() {
        return user.getUserId();
    }

    public boolean isWrittenBy(Long userId) {
        return this.getWriterId().equals(userId);
    }

    public boolean isVisibleTo(Long userId) {
        return this.isPublic || this.isWrittenBy(userId);
    }

    public boolean canAccess(Long userId) {
        if (isWrittenBy(userId)) {
            return true;
        }

        return !isHidden && isPublic;
    }

    public boolean containsNovel() {
        return novelId != null;
    }
}
