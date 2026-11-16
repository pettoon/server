package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.dto.RevisionChoice;
import com.pettoon.backend.domain.webtoon.dto.RevisionSelectResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageThumbnailService;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * E-2 수정 결과 선택(`수정 전` / `수정 후`).
 *
 * <p>선택을 저장할 컬럼은 따로 두지 않고, 파일의 소유 상태로 구분한다. (DB 변경 없음, 2026-10-28 결정)
 * <ul>
 *   <li>수정 후(AFTER): 부모 생성 건의 결과(합성 이미지와 컷)를 수정본의 파일로 바꾸고, 이미 저장된 만화면
 *       만화 이미지도 바꾼다. 부모의 옛 파일은 커밋 뒤에 지운다. 부모가 수정본과 같은 파일을 가리키면 "이미 적용".</li>
 *   <li>수정 전(BEFORE): 부모는 그대로 두고 수정본의 파일을 지우고 비운다. 수정본 파일이 비어 있으면 "이미 버림".</li>
 *   <li>한 번 정하면 되돌릴 수 없다. 같은 선택을 다시 보내면 그대로 성공하고, 반대 선택은 409이다.</li>
 * </ul>
 * 아직 저장 전(만화 만들기 중)인 부모는 만화가 없어서 생성 건만 바꾸고, 이어서 D-4로 저장한다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class RevisionSelectService {

    private static final int CUT_COUNT = 3;

    private final WebtoonGenerationRepository generationRepository;
    private final WebtoonRepository webtoonRepository;
    private final WebtoonService webtoonService;
    private final AfterCommitStorageCleaner storageCleaner;
    private final ImageThumbnailService thumbnailService;

    public RevisionSelectResponse select(Long userId, Long revisionId, RevisionChoice use) {
        // 같은 사용자의 저장(D-4)·삭제와 엇갈리지 않게 사용자 행을 먼저 잠근다.
        generationRepository.findUserForUpdate(userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.INVALID_INPUT));

        WebtoonGeneration revision = generationRepository.findByIdAndUserIdForUpdate(revisionId, userId)
                .filter(WebtoonGeneration::isRevision)
                .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));
        WebtoonGeneration parent = generationRepository.findByIdForUpdate(revision.getParent().getId())
                .orElseThrow(() -> new CustomException(CustomErrorCode.GENERATION_NOT_FOUND));

        // 수정이 끝나지 않았거나 실패·중단된 건은 고를 수 없다. (파일이 없어도 "이미 버림"과 구분된다)
        if (!WebtoonGeneration.SUCCEEDED.equals(revision.getStatus())) {
            throw new CustomException(CustomErrorCode.GENERATION_NOT_READY);
        }

        boolean discarded = revision.getResultImageUrl() == null;
        boolean applied = !discarded && revision.getResultImageUrl().equals(parent.getResultImageUrl());

        if (use == RevisionChoice.AFTER) {
            if (discarded) {
                throw new CustomException(CustomErrorCode.REVISION_ALREADY_SELECTED);
            }
            if (!applied) {
                apply(revision, parent);
            }
        } else {
            if (applied) {
                throw new CustomException(CustomErrorCode.REVISION_ALREADY_SELECTED);
            }
            if (!discarded) {
                discard(revision);
            }
        }

        return new RevisionSelectResponse(parent.getId(), use, savedWebtoon(userId, parent));
    }

    /** 부모의 결과를 수정본으로 바꾸고, 저장된 만화가 있으면 이미지도 바꾼다. 부모의 옛 파일은 커밋 뒤에 지운다. */
    private void apply(WebtoonGeneration revision, WebtoonGeneration parent) {
        List<String> oldFiles = new ArrayList<>();
        oldFiles.add(parent.getResultImageUrl());
        if (parent.getResultCutImageUrls() != null) {
            oldFiles.addAll(parent.getResultCutImageUrls());
        }

        parent.replaceResult(revision.getResultImageUrl(), revision.getResultCutImageUrls());
        webtoonRepository.findByGeneration_Id(parent.getId())
                .ifPresent(webtoon -> {
                    // 이전 이미지의 축소본도 쓸모가 없어지므로 커밋 뒤에 함께 지운다. (changeImage가 키를 비우기 전에 담는다)
                    // 저장된 키와 규칙으로 만든 키가 같으면 한 번만 지워진다. 저장 전인 생성 건은 축소본이 없어 여기에 오지 않는다.
                    oldFiles.add(webtoon.getThumbnailKey());
                    oldFiles.add(ThumbnailKeys.of(webtoon.getImageUrl()));
                    webtoon.changeImage(revision.getResultImageUrl());
                    // 새 이미지의 축소본을 만들고, 못 만들면 목록에는 원본이 나간다.
                    webtoon.updateThumbnail(thumbnailService.createWebtoonThumbnail(revision.getResultImageUrl()));
                });

        // 새 사진으로 고쳤다면 그 컷의 원본 사진도 새 사진으로 바꾼다. 상세·스토리의 원본 이미지가 이 값을 따라간다.
        if (revision.hasNewSourceImage() && parent.getSourceImageUrls() != null
                && parent.getSourceImageUrls().size() == CUT_COUNT) {
            oldFiles.add(parent.getSourceImageUrls().get(revision.getTargetCut() - 1));
            parent.replaceSourceImage(revision.getTargetCut(), revision.getSourceImageUrls().get(0));
            revision.clearSourceImages();
        }

        storageCleaner.deleteAfterCommit(oldFiles);
    }

    /** 수정본의 파일을 지우고 비운다. 수정 건 행은 한도 집계와 수정 1회 제한을 위해 남긴다. */
    private void discard(WebtoonGeneration revision) {
        List<String> files = new ArrayList<>();
        files.add(revision.getResultImageUrl());
        if (revision.getResultCutImageUrls() != null) {
            files.addAll(revision.getResultCutImageUrls());
        }
        // 새로 올린 사진도 쓰지 않으므로 지운다. (이 만화의 원래 원본 사진과는 다른 파일임을 E-1에서 확인했다)
        if (revision.hasNewSourceImage()) {
            files.addAll(revision.getSourceImageUrls());
        }
        revision.clearFiles();
        storageCleaner.deleteAfterCommit(files);
    }

    /** 이미 저장된 만화의 상세. 저장 전이면 null */
    private WebtoonDetailResponse savedWebtoon(Long userId, WebtoonGeneration parent) {
        return webtoonRepository.findByGeneration_Id(parent.getId())
                .map(Webtoon::getId)
                .map(webtoonId -> webtoonService.getDetail(userId, webtoonId))
                .orElse(null);
    }
}
