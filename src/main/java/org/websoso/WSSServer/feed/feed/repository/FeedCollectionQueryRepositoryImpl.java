package org.websoso.WSSServer.feed.feed.repository;

import static org.websoso.WSSServer.collection.domain.QCollection.collection;
import static org.websoso.WSSServer.feed.feed.domain.QFeed.feed;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.JPQLQuery;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.websoso.WSSServer.collection.domain.QCollectionNovel;
import org.websoso.WSSServer.feed.feed.repository.projection.FeedCollectionRow;
import org.websoso.WSSServer.novel.domain.QNovel;
import org.websoso.WSSServer.user.domain.QBlock;

@Repository
@RequiredArgsConstructor
public class FeedCollectionQueryRepositoryImpl implements FeedCollectionQueryRepository {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<FeedCollectionRow> findFeedCollectionRows(List<Long> feedIds, Long viewerId) {
        if (feedIds.isEmpty()) {
            return List.of();
        }

        return feedCollectionRowsQuery(feedIds, viewerId).fetch();
    }

    // 피드 한 건이 한 행이다. 같은 컬렉션을 연결한 피드가 여러 개여도 피드마다 작성자 차단 여부를 따로 판단한다.
    // 컬렉션이 삭제돼도 피드 행은 남아야 하므로 컬렉션과 대표 작품은 외부 조인으로 읽는다.
    private JPAQuery<FeedCollectionRow> feedCollectionRowsQuery(List<Long> feedIds, Long viewerId) {
        QNovel representativeNovel = new QNovel("feedCollectionRepresentativeNovel");

        return jpaQueryFactory
                .select(Projections.constructor(
                        FeedCollectionRow.class,
                        feed.feedId,
                        collection.collectionId,
                        collection.name,
                        collection.description,
                        collection.isPublic,
                        novelCount(),
                        representativeNovel.novelImage,
                        isBlockedWithWriter(),
                        isBlockedWithViewer(viewerId)
                ))
                .from(feed)
                .leftJoin(collection).on(feed.collectionId.eq(collection.collectionId))
                .leftJoin(representativeNovel).on(collection.representativeNovelId.eq(representativeNovel.novelId))
                .where(
                        feed.feedId.in(feedIds),
                        feed.collectionId.isNotNull()
                );
    }

    private JPQLQuery<Long> novelCount() {
        QCollectionNovel novelCountSub = new QCollectionNovel("feedCollectionNovelCountSub");

        return JPAExpressions
                .select(novelCountSub.collectionNovelId.count())
                .from(novelCountSub)
                .where(novelCountSub.collection.collectionId.eq(collection.collectionId));
    }

    // 피드 작성자와 컬렉션 소유자가 어느 방향이든 차단 관계인지. 비로그인 조회에도 적용한다.
    private Expression<Boolean> isBlockedWithWriter() {
        return hasBlockRelation(new QBlock("feedWriterCollectionBlock"), feed.user.userId);
    }

    // 조회자와 컬렉션 소유자가 어느 방향이든 차단 관계인지. 비로그인 조회에는 차단 관계가 없다.
    private Expression<Boolean> isBlockedWithViewer(Long viewerId) {
        if (viewerId == null) {
            return Expressions.FALSE;
        }

        return hasBlockRelation(new QBlock("feedViewerCollectionBlock"), Expressions.constant(viewerId));
    }

    private Expression<Boolean> hasBlockRelation(QBlock blockSub, Expression<Long> userId) {
        NumberExpression<Long> ownerId = collection.user.userId;

        return JPAExpressions
                .selectOne()
                .from(blockSub)
                .where(
                        blockSub.blockingId.eq(userId).and(blockSub.blockedId.eq(ownerId))
                                .or(blockSub.blockingId.eq(ownerId).and(blockSub.blockedId.eq(userId)))
                )
                .exists();
    }
}
