
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.album.repository.AlbumRepository;
import com.pettoon.backend.domain.album.repository.AlbumWebtoonRepository;
import com.pettoon.backend.domain.block.repository.UserBlockRepository;
import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import com.pettoon.backend.domain.notification.repository.NotificationRepository;
import com.pettoon.backend.domain.notification.repository.NotificationSettingRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.photo.entity.Photo;
import com.pettoon.backend.domain.photo.repository.PhotoRepository;
import com.pettoon.backend.domain.report.repository.ReportRepository;
import com.pettoon.backend.domain.story.repository.StoryCommentRepository;
import com.pettoon.backend.domain.story.repository.StoryLikeRepository;
import com.pettoon.backend.domain.story.repository.StoryRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.domain.webtoon.repository.WebtoonGenerationRepository;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.storage.StorageService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserWithdrawalServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AlbumWebtoonRepository albumWebtoonRepository;

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationSettingRepository notificationSettingRepository;

    @Mock
    private FcmTokenRepository fcmTokenRepository;

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private PetRepository petRepository;

    @Mock
    private StoryCommentRepository storyCommentRepository;

    @Mock
    private StoryLikeRepository storyLikeRepository;

    @Mock
    private StoryRepository storyRepository;

    @Mock
    private WebtoonRepository webtoonRepository;

    @Mock
    private WebtoonGenerationRepository webtoonGenerationRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private EntityManager entityManager;

    @Mock
    private UserBlockRepository userBlockRepository;

    @Mock
    private ReportRepository reportRepository;

    @InjectMocks
    private UserWithdrawalService userWithdrawalService;

    private static final Long USER_ID = 10000L;

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void 회원탈퇴시_DB커밋후_S3파일을_삭제한다() {

        // given
        User user = mock(User.class);
        Photo photo = mock(Photo.class);
        Webtoon webtoon = mock(Webtoon.class);
        WebtoonGeneration generation = mock(WebtoonGeneration.class);

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(photoRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(photo));

        when(webtoonRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(webtoon));

        when(webtoonGenerationRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(generation));

        when(photo.getImageUrl())
                .thenReturn("photos/test.jpg");

        when(webtoon.getImageUrl())
                .thenReturn("webtoons/test.jpg");

        when(generation.getResultImageUrl())
                .thenReturn("generations/result.jpg");

        when(generation.getSourceImageUrls())
                .thenReturn(List.of(
                        "generations/source1.jpg",
                        "generations/source2.jpg"
                ));

        when(generation.getResultCutImageUrls())
                .thenReturn(List.of(
                        "generations/cut1.jpg",
                        "generations/cut2.jpg",
                        "generations/cut3.jpg"
                ));

        // when
        userWithdrawalService.withdraw(USER_ID);

        // then
        // 커밋 전에는 S3 삭제가 실행되면 안 된다.
        verify(storageService, never())
                .delete(anyString());

        // 회원 삭제 로직 실행 확인
        verify(userRepository).deleteById(USER_ID);

        // 실제 커밋 이후 호출되는 콜백을 수동 실행
        triggerAfterCommit();

        // S3 파일 삭제 검증
        verify(storageService).delete("photos/test.jpg");
        verify(storageService).delete("webtoons/test.jpg");
        verify(storageService).delete("generations/result.jpg");

        verify(storageService).delete("generations/source1.jpg");
        verify(storageService).delete("generations/source2.jpg");

        verify(storageService).delete("generations/cut1.jpg");
        verify(storageService).delete("generations/cut2.jpg");
        verify(storageService).delete("generations/cut3.jpg");

        // 만화 이미지의 축소본 키도 규칙으로 만들어 함께 지운다 (축소본이 없어도 지워지는 것은 문제없다)
        verify(storageService).delete("webtoons/test-thumb.jpg");

        verify(storageService, times(9))
                .delete(anyString());
    }

    @Test
    void 회원탈퇴시_중복된_S3파일키는_한번만_삭제한다() {

        // given
        User user = mock(User.class);
        Photo photo = mock(Photo.class);
        Webtoon webtoon = mock(Webtoon.class);

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(photoRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(photo));

        when(webtoonRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(webtoon));

        when(photo.getImageUrl())
                .thenReturn("shared/test.jpg");

        when(webtoon.getImageUrl())
                .thenReturn("shared/test.jpg");

        // when
        userWithdrawalService.withdraw(USER_ID);
        triggerAfterCommit();

        // then
        verify(storageService, times(1))
                .delete("shared/test.jpg");

        // 같은 키는 한 번만 지우고, 만화 이미지의 축소본 키가 더해진다
        verify(storageService, times(1))
                .delete("shared/test-thumb.jpg");

        verify(storageService, times(2))
                .delete(anyString());
    }

    @Test
    void 회원탈퇴시_만화와_반려동물_프로필의_축소본도_삭제한다() {

        // given
        User user = mock(User.class);
        Webtoon webtoon = mock(Webtoon.class);
        Pet pet = mock(Pet.class);

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(webtoonRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(webtoon));

        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));

        when(webtoon.getImageUrl()).thenReturn("dev/webtoon-result/1/6/merged.png");
        when(webtoon.getThumbnailKey()).thenReturn("dev/webtoon-result/1/6/merged-thumb.jpg");

        when(pet.getProfileImageKey()).thenReturn("pets/a.jpg");
        when(pet.getProfileThumbnailKey()).thenReturn("pets/a-thumb.jpg");

        // when
        userWithdrawalService.withdraw(USER_ID);

        // 커밋 전에는 지우지 않는다
        verify(storageService, never()).delete(anyString());
        triggerAfterCommit();

        // then: 원본과 축소본이 모두 지워지고, 저장된 키와 규칙으로 만든 키가 같으면 한 번만 지운다
        verify(storageService, times(1)).delete("dev/webtoon-result/1/6/merged.png");
        verify(storageService, times(1)).delete("dev/webtoon-result/1/6/merged-thumb.jpg");
        verify(storageService, times(1)).delete("pets/a.jpg");
        verify(storageService, times(1)).delete("pets/a-thumb.jpg");
        verify(storageService, times(4)).delete(anyString());
    }

    @Test
    void 회원탈퇴시_축소본_키가_비어_있어도_규칙으로_만든_축소본을_삭제한다() {

        // given: 축소본 키를 DB에 저장하지 못했지만 파일은 남아 있을 수 있다
        User user = mock(User.class);
        Webtoon webtoon = mock(Webtoon.class);
        Pet pet = mock(Pet.class);

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(webtoonRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(webtoon));

        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));

        when(webtoon.getImageUrl()).thenReturn("dev/webtoon-result/1/6/merged.png");
        when(webtoon.getThumbnailKey()).thenReturn(null);

        when(pet.getProfileImageKey()).thenReturn("pets/a.jpg");
        when(pet.getProfileThumbnailKey()).thenReturn(null);

        // when
        userWithdrawalService.withdraw(USER_ID);
        triggerAfterCommit();

        // then
        verify(storageService).delete("dev/webtoon-result/1/6/merged-thumb.jpg");
        verify(storageService).delete("pets/a-thumb.jpg");
        verify(storageService, times(4)).delete(anyString());
    }

    @Test
    void 프로필_사진이_없는_반려동물은_축소본도_지우지_않는다() {

        // given
        User user = mock(User.class);
        Pet pet = mock(Pet.class);

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));

        when(pet.getProfileImageKey()).thenReturn(null);
        when(pet.getProfileThumbnailKey()).thenReturn(null);

        // when
        userWithdrawalService.withdraw(USER_ID);
        triggerAfterCommit();

        // then
        verifyNoInteractions(storageService);
    }

    @Test
    void S3파일삭제중_예외가발생해도_나머지파일삭제를_계속한다() {

        // given
        User user = mock(User.class);
        Photo photo = mock(Photo.class);
        Webtoon webtoon = mock(Webtoon.class);

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(photoRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(photo));

        when(webtoonRepository.findByUser_Id(USER_ID))
                .thenReturn(List.of(webtoon));

        when(photo.getImageUrl())
                .thenReturn("photos/test.jpg");

        when(webtoon.getImageUrl())
                .thenReturn("webtoons/test.jpg");

        // 한 파일 삭제 시 예외 발생
        doAnswer(invocation -> {
            String key = invocation.getArgument(0);

            if ("photos/test.jpg".equals(key)) {
                throw new RuntimeException("S3 삭제 실패");
            }

            return null;
        }).when(storageService).delete(anyString());

        // when
        userWithdrawalService.withdraw(USER_ID);

        // then
        assertDoesNotThrow(this::triggerAfterCommit);

        // 실패한 파일도 삭제 시도했는지 확인
        verify(storageService)
                .delete("photos/test.jpg");

        // 다른 파일도 삭제 시도했는지 확인
        verify(storageService)
                .delete("webtoons/test.jpg");

        // 만화 이미지의 축소본도 시도한다
        verify(storageService)
                .delete("webtoons/test-thumb.jpg");

        verify(storageService, times(3))
                .delete(anyString());
    }

    // 등록된 트랜잭션 커밋 콜백을 수동 실행
    private void triggerAfterCommit() {

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager.getSynchronizations();

        assertFalse(
                synchronizations.isEmpty(),
                "트랜잭션 동기화 콜백이 등록되어 있어야 합니다."
        );

        for (TransactionSynchronization synchronization : synchronizations) {
            synchronization.afterCommit();
        }
    }
}
