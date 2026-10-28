package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F-4 만화 삭제. 같은 날 교체(D-4)와 같은 규칙(연결된 스토리·좋아요·댓글 삭제, 커밋 뒤 파일 정리)을 쓴다. */
@Service
@RequiredArgsConstructor
public class WebtoonDeleteService {

    private final WebtoonRepository webtoonRepository;
    private final WebtoonDeletionService deletionService;

    @Transactional
    public void delete(Long userId, Long webtoonId) {
        Webtoon webtoon = webtoonRepository.findByIdAndUser_Id(webtoonId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND));

        deletionService.deleteWithStories(webtoon);
    }
}
