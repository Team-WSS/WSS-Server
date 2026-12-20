package org.websoso.WSSServer.novel.service;

import static org.websoso.WSSServer.exception.error.CustomNovelError.NOVEL_NOT_FOUND;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.websoso.WSSServer.domain.Genre;
import org.websoso.WSSServer.domain.common.ContentType;
import org.websoso.WSSServer.dto.platform.PlatformGetResponse;
import org.websoso.WSSServer.exception.exception.CustomNovelException;
import org.websoso.WSSServer.library.domain.Keyword;
import org.websoso.WSSServer.novel.domain.Novel;
import org.websoso.WSSServer.novel.domain.NovelGenre;
import org.websoso.WSSServer.novel.repository.NovelGenreRepository;
import org.websoso.WSSServer.novel.repository.NovelPlatformRepository;
import org.websoso.WSSServer.novel.repository.NovelRepository;

@Service
@RequiredArgsConstructor
public class NovelServiceImpl {

    private final NovelRepository novelRepository;
    private final NovelGenreRepository novelGenreRepository;
    private final NovelPlatformRepository novelPlatformRepository;

    @Transactional(readOnly = true)
    public Novel getNovelOrException(Long novelId) {
        return novelRepository.findById(novelId)
                .orElseThrow(() -> new CustomNovelException(NOVEL_NOT_FOUND,
                        "novel with the given id is not found"));
    }

    @Transactional(readOnly = true)
    public Novel getNovelWithStatisticsOrException(Long novelId) {
        return novelRepository.findByIdWithStatistics(novelId)
                .orElseThrow(() -> new CustomNovelException(NOVEL_NOT_FOUND,
                        "novel with the given id is not found"));
    }

    @Transactional(readOnly = true)
    public Optional<Novel> findOptionalNovel(Long novelId) {
        if (novelId == null) {
            return Optional.empty();
        }

        return Optional.of(getNovelOrException(novelId));
    }

    @Transactional(readOnly = true)
    public void validateNovelExistsIfPresent(Long novelId) {
        if (novelId != null) {
            getNovelOrException(novelId);
        }
    }

    @Transactional(readOnly = true)
    public List<Novel> getNovelsWithGenresByIds(List<Long> novelIds) {
        if (novelIds == null || novelIds.isEmpty()) {
            return List.of();
        }

        return novelRepository.findAllByNovelIdInWithGenres(novelIds);
    }

    @Transactional(readOnly = true)
    public List<Novel> findAllByIds(List<Long> novelIds) {
        return novelRepository.findAllById(novelIds);
    }

    // 검색어와 작품 유형으로 작품을 검색한다.
    public Page<Novel> searchNovels(PageRequest pageRequest, String searchQuery, List<ContentType> contentTypes) {
        return novelRepository.findSearchedNovels(pageRequest, searchQuery, contentTypes);
    }

    // 검색어 자동완성 후보 작품을 작품 유형으로 걸러 조회한다.
    public List<Novel> getAutocompleteNovels(String searchQuery, int getSize, List<ContentType> contentTypes) {
        return novelRepository.findAutocompleteNovels(searchQuery, getSize, contentTypes);
    }

    // 상세 탐색 조건과 작품 유형으로 작품을 조회한다.
    public Page<Novel> findFilteredNovels(PageRequest pageRequest, List<Genre> genres, List<Keyword> keywords,
                                          Boolean isCompleted, Float novelRatingStart, Float novelRatingEnd,
                                          List<String> platformNames, List<ContentType> contentTypes) {
        return novelRepository.findFilteredNovels(pageRequest, genres, isCompleted, novelRatingStart, novelRatingEnd,
                keywords, platformNames, contentTypes);
    }

    public List<NovelGenre> getGenresByNovel(Novel novel) {
        return novelGenreRepository.findAllByNovel(novel);
    }

    public List<PlatformGetResponse> getPlatforms(Novel novel) {
        return novelPlatformRepository.findAllByNovel(novel).stream()
                .map(PlatformGetResponse::of)
                .toList();
    }

    public List<Novel> getSelectedPopularNovels(List<Long> selectedPopularNovelIds) {
        return novelRepository.findAllById(selectedPopularNovelIds);
    }

    // 작품 ID 중 요청한 작품 유형에 해당하는 ID만 섞을 수 있는 목록으로 반환한다.
    public List<Long> filterNovelIdsByContentTypes(List<Long> novelIds, List<ContentType> contentTypes) {
        if (novelIds == null || novelIds.isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(novelRepository.findNovelIdsByContentTypes(novelIds, contentTypes));
    }

}
