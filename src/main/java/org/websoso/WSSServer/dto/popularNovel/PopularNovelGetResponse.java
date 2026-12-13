package org.websoso.WSSServer.dto.popularNovel;

import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.user.domain.AvatarProfile;
import org.websoso.WSSServer.feed.feed.domain.Feed;
import org.websoso.WSSServer.novel.domain.Novel;
import java.util.List;
import org.websoso.support.logging.masking.MaskingPolicy;
import org.websoso.support.logging.masking.SensitiveData;

public record PopularNovelGetResponse(
        Long novelId,
        String title,
        String novelImage,
        String avatarImage,
        @SensitiveData(MaskingPolicy.NAME)
        String nickname,
        String feedContent,
        List<String> keywords,
        String author,
        String genreName,
        String novelDescription,
        boolean isNovelCompleted,
        ContentType contentType
) {

    // 오늘의 발견 작품과 대표 피드(없으면 작품 소개)로 응답을 만든다. 작품 유형을 함께 담는다.
    public static PopularNovelGetResponse of(Novel novel, AvatarProfile avatarProfile, Feed feed, List<String> keywords) {
        if (avatarProfile == null && feed == null) {
            return new PopularNovelGetResponse(
                    novel.getNovelId(),
                    novel.getTitle(),
                    novel.getNovelImage(),
                    null,
                    null,
                    novel.getNovelDescription(),
                    keywords,
                    novel.getAuthor(),
                    novel.getFirstGenreName(),
                    novel.getNovelDescription(),
                    novel.getIsCompleted(),
                    novel.getContentType()
            );
        }
        return new PopularNovelGetResponse(
                novel.getNovelId(),
                novel.getTitle(),
                novel.getNovelImage(),
                avatarProfile.getAvatarProfileImage(),
                feed.getUser().getNickname(),
                feed.getFeedContent(),
                keywords,
                novel.getAuthor(),
                novel.getFirstGenreName(),
                novel.getNovelDescription(),
                novel.getIsCompleted(),
                novel.getContentType()
        );
    }
}
