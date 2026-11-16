
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.album.repository.AlbumRepository;
import com.pettoon.backend.domain.album.repository.AlbumWebtoonRepository;
import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import com.pettoon.backend.domain.notification.repository.NotificationRepository;
import com.pettoon.backend.domain.notification.repository.NotificationSettingRepository;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.photo.entity.Photo;
import com.pettoon.backend.domain.photo.repository.PhotoRepository;
import com.pettoon.backend.domain.report.entity.ReportTargetType;
import com.pettoon.backend.domain.report.repository.ReportRepository;
import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.ThumbnailKeys;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserWithdrawalService {

    private final UserRepository userRepository;

    private final AlbumWebtoonRepository albumWebtoonRepository;
    private final AlbumRepository albumRepository;

    private final FollowRepository followRepository;

    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final FcmTokenRepository fcmTokenRepository;

    private final PhotoRepository photoRepository;
    private final PetRepository petRepository;

    private final StoryCommentRepository storyCommentRepository;
    private final StoryLikeRepository storyLikeRepository;
    private final StoryRepository storyRepository;

    private final WebtoonRepository webtoonRepository;
    private final WebtoonGenerationRepository webtoonGenerationRepository;

    private final StorageService storageService;
    private final EntityManager entityManager;

    private final UserBlockRepository userBlockRepository;
    private final ReportRepository reportRepository;

    @Transactional
    public void withdraw(Long userId) {

        // 1. 회원 존재 여부 확인
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.USER_NOT_FOUND
                ));

        // 2. DB 삭제 전에 S3 파일 키 수집
        Set<String> fileKeys = new HashSet<>();

        // 사진 이미지
        for (Photo photo : photoRepository.findByUser_Id(userId)) {
            addKey(fileKeys, photo.getImageUrl());
        }

        // 웹툰 이미지와 목록용 축소본 (저장된 키와 규칙으로 만든 키가 같으면 한 번만 지운다)
        for (Webtoon webtoon : webtoonRepository.findByUser_Id(userId)) {
            addKey(fileKeys, webtoon.getImageUrl());
            addKey(fileKeys, webtoon.getThumbnailKey());
            addKey(fileKeys, ThumbnailKeys.of(webtoon.getImageUrl()));
        }

        // 웹툰 생성 기록 이미지
        for (WebtoonGeneration generation :
                webtoonGenerationRepository.findByUser_Id(userId)) {

            addKey(fileKeys, generation.getResultImageUrl());
            addKeys(fileKeys, generation.getSourceImageUrls());
            addKeys(fileKeys, generation.getResultCutImageUrls());
        }

        // 반려동물 프로필 이미지와 목록용 축소본
        petRepository.findByUserId(userId)
                .ifPresent(pet -> {
                    addKey(fileKeys, pet.getProfileImageKey());
                    addKey(fileKeys, pet.getProfileThumbnailKey());
                    addKey(fileKeys, ThumbnailKeys.of(pet.getProfileImageKey()));
                });

        // 3. 회원 탈퇴 관련 신고 데이터 삭제

        // 탈퇴자가 작성한 신고 + 탈퇴자를 대상으로 한 사용자 신고 삭제
        reportRepository.deleteUserReportsForWithdrawal(
                userId,
                ReportTargetType.USER
        );

        // 탈퇴자의 스토리 및 삭제 대상 댓글에 대한 신고 삭제
        reportRepository.deleteContentReportsForWithdrawal(userId);

        // 3. 알림 관련 데이터 삭제
        notificationSettingRepository.deleteByUser_Id(userId);
        fcmTokenRepository.deleteByUser_Id(userId);
        notificationRepository.deleteForWithdrawal(userId);

        // 4. 댓글 관련 데이터 삭제
        // 미사용 댓글 좋아요 테이블의 FK 데이터 정리
        storyCommentRepository.deleteCommentLikesForWithdrawal(userId);

        // 부모 댓글 참조 해제
        storyCommentRepository.unlinkCommentsForWithdrawal(userId);

        // 댓글 및 대댓글 삭제
        storyCommentRepository.deleteCommentsForWithdrawal(userId);

        // 5. 스토리 좋아요 삭제
        storyLikeRepository.deleteForWithdrawal(userId);

        // 6. 스토리 삭제
        storyRepository.deleteForWithdrawal(userId);

        // 7. 팔로우 관계 삭제
        followRepository.deleteForWithdrawal(userId);

        // 차단 관계 삭제 (차단한 경우 + 차단당한 경우)
        userBlockRepository.deleteByBlocker_IdOrBlocked_Id(userId, userId);

        // 앨범과 웹툰 연결 데이터 삭제
        albumWebtoonRepository.deleteForWithdrawal(userId);

        // 탈퇴자의 웹툰을 참조하는 앨범 표지 해제
        albumRepository.clearCoverForWithdrawal(userId);

        // 탈퇴자의 앨범 삭제
        albumRepository.deleteForWithdrawal(userId);

        // 웹툰 삭제
        webtoonRepository.deleteForWithdrawal(userId);

        // 11. 웹툰 생성 기록의 부모 관계 해제
        webtoonGenerationRepository.unlinkParentsForWithdrawal(userId);

        // 12. 웹툰 생성 기록 삭제
        webtoonGenerationRepository.deleteForWithdrawal(userId);

        // 13. 사진 삭제
        photoRepository.deleteByUser_Id(userId);

        // 14. 반려동물 삭제
        petRepository.deleteByUserId(userId);

        // 15. 회원 삭제
        entityManager.flush();
        entityManager.clear();

        userRepository.deleteById(userId);

        // 16. DB 커밋 성공 후 S3 파일 삭제
        Set<String> keysToDelete = Set.copyOf(fileKeys);

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        for (String key : keysToDelete) {
                            try {
                                storageService.delete(key);

                            } catch (Exception e) {
                                log.error(
                                        "회원탈퇴 S3 파일 삭제 실패. key={}",
                                        key,
                                        e
                                );
                            }
                        }
                    }
                }
        );
    }

    // 단일 S3 키 수집
    private void addKey(Set<String> keys, String key) {

        if (key != null && !key.isBlank()) {
            keys.add(key);
        }
    }

    // 여러 S3 키 수집
    private void addKeys(Set<String> keys, List<String> values) {

        if (values == null) {
            return;
        }

        for (String value : values) {
            addKey(keys, value);
        }
    }
}
