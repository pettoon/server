
package com.pettoon.backend.domain.pet.service;

import com.pettoon.backend.domain.pet.dto.PetCreateRequest;
import com.pettoon.backend.domain.pet.dto.PetCreateResponse;
import com.pettoon.backend.domain.pet.dto.PetDetailResponse;
import com.pettoon.backend.domain.pet.dto.PetUpdateRequest;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.image.ImageThumbnailService;
import com.pettoon.backend.global.storage.StorageService;
import com.pettoon.backend.global.storage.ThumbnailKeys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PetServiceTest {

    @Mock
    private PetRepository petRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private ImageThumbnailService thumbnailService;

    @InjectMocks
    private PetService petService;

    private static final Long USER_ID = 1L;
    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;

    private PetCreateRequest request;
    private MockMultipartFile profileImage;

    @BeforeEach
    void setUp() {
        request = createRequest(
                PetSpecies.DOG,
                "말티즈"
        );

        profileImage = createImage(
                "choco.jpeg",
                "image/jpeg"
        );
    }

    private PetCreateRequest createRequest(
            PetSpecies species,
            String breed
    ) {
        return new PetCreateRequest(
                "초코",
                PetGender.MALE,
                LocalDate.of(2023, 5, 15),
                species,
                breed
        );
    }

    private MockMultipartFile createImage(
            String filename,
            String contentType
    ) {
        return new MockMultipartFile(
                "profileImage",
                filename,
                contentType,
                "test image content".getBytes()
        );
    }

    private void mockExistingUser() {
        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(mock(User.class)));
    }

    private void mockSuccessfulSave(Long petId) {
        Pet savedPet = mock(Pet.class);

        when(petRepository.saveAndFlush(any(Pet.class)))
                .thenReturn(savedPet);

        when(savedPet.getId()).thenReturn(petId);
    }

    // =========================
    // 반려동물 등록 테스트
    // =========================

    @Test
    void 반려동물_등록에_성공한다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(2L);

        // when
        PetCreateResponse response =
                petService.createPet(
                        USER_ID,
                        request,
                        profileImage
                );

        // then
        assertThat(response.petId()).isEqualTo(2L);

        ArgumentCaptor<String> keyCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(storageService).put(
                keyCaptor.capture(),
                any(byte[].class),
                eq("image/jpeg")
        );

        String imageKey = keyCaptor.getValue();

        assertThat(imageKey)
                .startsWith("pets/")
                .endsWith(".jpg");

        verify(petRepository).saveAndFlush(any(Pet.class));
    }

    @Test
    void PNG_이미지로_등록할_수_있다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(3L);

        MockMultipartFile pngImage =
                createImage("choco.png", "image/png");

        // when
        PetCreateResponse response =
                petService.createPet(
                        USER_ID,
                        request,
                        pngImage
                );

        // then
        assertThat(response.petId()).isEqualTo(3L);

        verify(storageService).put(
                endsWith(".png"),
                any(byte[].class),
                eq("image/png")
        );
    }

    @Test
    void WEBP_이미지로_등록할_수_있다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(4L);

        MockMultipartFile webpImage =
                createImage("choco.webp", "image/webp");

        // when
        PetCreateResponse response =
                petService.createPet(
                        USER_ID,
                        request,
                        webpImage
                );

        // then
        assertThat(response.petId()).isEqualTo(4L);

        verify(storageService).put(
                endsWith(".webp"),
                any(byte[].class),
                eq("image/webp")
        );
    }

    @Test
    void 기타_동물은_견종_없이_등록할_수_있다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(5L);

        PetCreateRequest otherRequest =
                createRequest(PetSpecies.OTHER, null);

        // when
        PetCreateResponse response =
                petService.createPet(
                        USER_ID,
                        otherRequest,
                        profileImage
                );

        // then
        assertThat(response.petId()).isEqualTo(5L);

        verify(petRepository).saveAndFlush(any(Pet.class));
    }

    @Test
    void 존재하지_않는_사용자는_등록할_수_없다() {
        // given
        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        profileImage
                )
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storageService);
        verify(petRepository, never())
                .saveAndFlush(any(Pet.class));
    }

    @Test
    void 이미_등록된_반려동물이_있으면_예외가_발생한다() {
        // given
        mockExistingUser();

        when(petRepository.existsByUserId(USER_ID))
                .thenReturn(true);

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        profileImage
                )
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storageService);

        verify(petRepository, never())
                .saveAndFlush(any(Pet.class));
    }

    @Test
    void 잘못된_견종이면_예외가_발생한다() {
        // given
        mockExistingUser();

        PetCreateRequest invalidRequest =
                createRequest(
                        PetSpecies.DOG,
                        "러시안 블루"
                );

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        invalidRequest,
                        profileImage
                )
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storageService);
    }

    // Issue #25: 이미지 선택 항목
    @Test
    void 프로필_이미지_없이_반려동물을_등록할_수_있다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(6L);

        // when
        PetCreateResponse response =
                petService.createPet(
                        USER_ID,
                        request,
                        null
                );

        // then
        assertThat(response.petId()).isEqualTo(6L);

        ArgumentCaptor<Pet> petCaptor =
                ArgumentCaptor.forClass(Pet.class);

        verify(petRepository).saveAndFlush(petCaptor.capture());

        assertThat(petCaptor.getValue().getProfileImageKey())
                .isNull();

        verifyNoInteractions(storageService);
    }

    // Issue #25: 모든 선택 항목 생략
    @Test
    void 선택_항목을_모두_생략해도_반려동물을_등록할_수_있다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(7L);

        PetCreateRequest optionalRequest = new PetCreateRequest(
                "초코",
                PetGender.MALE,
                null,
                PetSpecies.DOG,
                null
        );

        // when
        PetCreateResponse response =
                petService.createPet(
                        USER_ID,
                        optionalRequest,
                        null
                );

        // then
        assertThat(response.petId()).isEqualTo(7L);

        ArgumentCaptor<Pet> petCaptor =
                ArgumentCaptor.forClass(Pet.class);

        verify(petRepository).saveAndFlush(petCaptor.capture());

        Pet savedPet = petCaptor.getValue();

        assertThat(savedPet.getName()).isEqualTo("초코");
        assertThat(savedPet.getGender()).isEqualTo(PetGender.MALE);
        assertThat(savedPet.getSpecies()).isEqualTo(PetSpecies.DOG);

        assertThat(savedPet.getBirthDate()).isNull();
        assertThat(savedPet.getBreed()).isNull();
        assertThat(savedPet.getProfileImageKey()).isNull();

        verifyNoInteractions(storageService);
    }

    @Test
    void 빈_이미지는_등록할_수_없다() {
        // given
        mockExistingUser();

        MockMultipartFile emptyImage =
                new MockMultipartFile(
                        "profileImage",
                        "empty.jpg",
                        "image/jpeg",
                        new byte[0]
                );

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        emptyImage
                )
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storageService);
    }

    @Test
    void 이미지가_5MB를_초과하면_예외가_발생한다() {
        // given
        mockExistingUser();

        MultipartFile largeImage = mock(MultipartFile.class);

        when(largeImage.isEmpty()).thenReturn(false);
        when(largeImage.getSize())
                .thenReturn(MAX_IMAGE_SIZE + 1);

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        largeImage
                )
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storageService);
    }

    @Test
    void 지원하지_않는_이미지_형식이면_예외가_발생한다() {
        // given
        mockExistingUser();

        MockMultipartFile invalidImage =
                createImage(
                        "choco.gif",
                        "image/gif"
                );

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        invalidImage
                )
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(storageService);
    }

    @Test
    void DB_저장에_실패하면_업로드한_이미지를_삭제한다() {
        // given
        mockExistingUser();

        when(petRepository.saveAndFlush(any(Pet.class)))
                .thenThrow(new RuntimeException("DB 저장 실패"));

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        profileImage
                )
        ).isInstanceOf(RuntimeException.class)
                .hasMessage("DB 저장 실패");

        ArgumentCaptor<String> keyCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(storageService).put(
                keyCaptor.capture(),
                any(byte[].class),
                eq("image/jpeg")
        );

        verify(storageService)
                .delete(keyCaptor.getValue());
    }

    @Test
    void 이미지로_등록하면_업로드한_사진_바이트로_축소본을_만들어_키를_함께_저장한다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(2L);
        when(thumbnailService.createProfileThumbnail(anyString(), any(byte[].class)))
                .thenAnswer(invocation -> ThumbnailKeys.of(invocation.getArgument(0)));

        // when
        petService.createPet(USER_ID, request, profileImage);

        // then
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(storageService).put(keyCaptor.capture(), any(byte[].class), eq("image/jpeg"));
        String imageKey = keyCaptor.getValue();

        ArgumentCaptor<byte[]> bytesCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(thumbnailService).createProfileThumbnail(eq(imageKey), bytesCaptor.capture());
        assertThat(bytesCaptor.getValue()).isEqualTo("test image content".getBytes());

        ArgumentCaptor<Pet> petCaptor = ArgumentCaptor.forClass(Pet.class);
        verify(petRepository).saveAndFlush(petCaptor.capture());
        assertThat(petCaptor.getValue().getProfileImageKey()).isEqualTo(imageKey);
        assertThat(petCaptor.getValue().getProfileThumbnailKey()).isEqualTo(ThumbnailKeys.of(imageKey));
    }

    @Test
    void 축소본을_만들지_못해도_등록은_성공하고_축소본_키는_비어_있다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(2L);
        when(thumbnailService.createProfileThumbnail(anyString(), any(byte[].class))).thenReturn(null);

        // when
        PetCreateResponse response = petService.createPet(USER_ID, request, profileImage);

        // then
        assertThat(response.petId()).isEqualTo(2L);
        ArgumentCaptor<Pet> petCaptor = ArgumentCaptor.forClass(Pet.class);
        verify(petRepository).saveAndFlush(petCaptor.capture());
        assertThat(petCaptor.getValue().getProfileThumbnailKey()).isNull();
    }

    @Test
    void 이미지_없이_등록하면_축소본을_만들지_않는다() {
        // given
        mockExistingUser();
        mockSuccessfulSave(2L);

        // when
        petService.createPet(USER_ID, request, null);

        // then
        verifyNoInteractions(thumbnailService);
    }

    @Test
    void DB_저장에_실패하면_업로드한_이미지의_축소본도_삭제한다() {
        // given
        mockExistingUser();
        when(petRepository.saveAndFlush(any(Pet.class))).thenThrow(new RuntimeException("DB 저장 실패"));

        // when
        assertThatThrownBy(() -> petService.createPet(USER_ID, request, profileImage))
                .isInstanceOf(RuntimeException.class);

        // then
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(storageService).put(keyCaptor.capture(), any(byte[].class), eq("image/jpeg"));
        verify(storageService).delete(keyCaptor.getValue());
        verify(storageService).delete(ThumbnailKeys.of(keyCaptor.getValue()));
    }

    @Test
    void 이미지_읽기에_실패하면_예외가_발생한다()
            throws IOException {
        // given
        mockExistingUser();

        MultipartFile invalidImage =
                mock(MultipartFile.class);

        when(invalidImage.isEmpty()).thenReturn(false);
        when(invalidImage.getSize()).thenReturn(100L);
        when(invalidImage.getContentType())
                .thenReturn("image/jpeg");

        when(invalidImage.getBytes())
                .thenThrow(new IOException("이미지 읽기 실패"));

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        invalidImage
                )
        ).isInstanceOf(CustomException.class);

        verify(storageService, never()).put(
                anyString(),
                any(byte[].class),
                anyString()
        );
    }

    @Test
    void 이미지_저장소에서_오류가_발생하면_DB에_저장하지_않는다() {
        // given
        mockExistingUser();

        doThrow(new RuntimeException("Storage 저장 실패"))
                .when(storageService)
                .put(
                        anyString(),
                        any(byte[].class),
                        eq("image/jpeg")
                );

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        profileImage
                )
        ).isInstanceOf(RuntimeException.class)
                .hasMessage("Storage 저장 실패");

        verify(petRepository, never())
                .saveAndFlush(any(Pet.class));
    }

    // =========================
    // 반려동물 조회 테스트
    // =========================

    @Test
    void 내_반려동물_조회에_성공한다() {
        // given
        Pet pet = mock(Pet.class);
        LocalDate birthDate = LocalDate.of(2023, 5, 15);

        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));

        when(pet.getId()).thenReturn(2L);
        when(pet.getName()).thenReturn("초코");
        when(pet.getGender()).thenReturn(PetGender.MALE);
        when(pet.getBirthDate()).thenReturn(birthDate);
        when(pet.getSpecies()).thenReturn(PetSpecies.DOG);
        when(pet.getBreed()).thenReturn("말티즈");
        when(pet.getProfileImageKey()).thenReturn("pets/choco.jpg");

        when(storageService.presignGet("pets/choco.jpg"))
                .thenReturn("https://example.com/choco.jpg");

        // when
        PetDetailResponse response = petService.getMyPet(USER_ID);

        // then
        assertThat(response.petId()).isEqualTo(2L);
        assertThat(response.name()).isEqualTo("초코");
        assertThat(response.gender()).isEqualTo("MALE");
        assertThat(response.age()).isEqualTo(
                Period.between(birthDate, LocalDate.now()).getYears()
        );
        assertThat(response.birthDate()).isEqualTo("2023-05-15");
        assertThat(response.species()).isEqualTo("DOG");
        assertThat(response.breed()).isEqualTo("말티즈");
        assertThat(response.profileImageUrl())
                .isEqualTo("https://example.com/choco.jpg");
    }

    @Test
    void 등록된_반려동물이_없으면_조회에_실패한다() {
        // given
        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> petService.getMyPet(USER_ID))
                .isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.PET_NOT_FOUND);
                });

        verifyNoInteractions(storageService);
    }

    @Test
    void 반려동물_조회시_저장된_이미지_Key로_URL을_생성한다() {
        // given
        Pet pet = mock(Pet.class);
        String imageKey = "pets/test-image.jpg";

        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));

        when(pet.getBirthDate())
                .thenReturn(LocalDate.of(2023, 5, 15));
        when(pet.getGender()).thenReturn(PetGender.MALE);
        when(pet.getSpecies()).thenReturn(PetSpecies.DOG);
        when(pet.getProfileImageKey()).thenReturn(imageKey);

        when(storageService.presignGet(imageKey))
                .thenReturn("https://example.com/test-image.jpg");

        // when
        PetDetailResponse response = petService.getMyPet(USER_ID);

        // then
        verify(storageService).presignGet(imageKey);

        assertThat(response.profileImageUrl())
                .isEqualTo("https://example.com/test-image.jpg");

        verify(storageService, never()).put(
                anyString(),
                any(byte[].class),
                anyString()
        );
    }

    // Issue #25: 선택 항목이 없는 반려동물 조회
    @Test
    void 선택_항목이_없는_반려동물도_조회할_수_있다() {
        // given
        Pet pet = Pet.create(
                mock(User.class),
                "초코",
                PetSpecies.DOG,
                null,
                PetGender.MALE,
                null,
                null
        );

        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));

        // when
        PetDetailResponse response = petService.getMyPet(USER_ID);

        // then
        assertThat(response.name()).isEqualTo("초코");
        assertThat(response.gender()).isEqualTo("MALE");
        assertThat(response.species()).isEqualTo("DOG");

        assertThat(response.age()).isNull();
        assertThat(response.birthDate()).isNull();
        assertThat(response.breed()).isNull();
        assertThat(response.profileImageUrl()).isNull();

        verifyNoInteractions(storageService);
    }

    // =========================
    // 반려동물 수정 테스트
    // =========================

    private Pet createExistingPet() {
        return Pet.create(
                mock(User.class),
                "초코",
                PetSpecies.DOG,
                "말티즈",
                PetGender.MALE,
                LocalDate.of(2023, 5, 15),
                "pets/choco.jpg"
        );
    }

    private void mockExistingPet(Pet pet) {
        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(pet));
    }

    private PetUpdateRequest createUpdateRequest(
            String name,
            PetGender gender,
            LocalDate birthDate,
            PetSpecies species,
            String breed
    ) {
        return new PetUpdateRequest(
                name,
                gender,
                birthDate,
                species,
                breed
        );
    }

    @Test
    void 반려동물_이름만_수정하면_다른_정보는_유지된다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                "콩이", null, null, null, null
        );

        // when
        petService.updateMyPet(USER_ID, updateRequest, null);

        // then
        assertThat(pet.getName()).isEqualTo("콩이");
        assertThat(pet.getGender()).isEqualTo(PetGender.MALE);
        assertThat(pet.getBirthDate())
                .isEqualTo(LocalDate.of(2023, 5, 15));
        assertThat(pet.getSpecies()).isEqualTo(PetSpecies.DOG);
        assertThat(pet.getBreed()).isEqualTo("말티즈");
        assertThat(pet.getProfileImageKey())
                .isEqualTo("pets/choco.jpg");

        verifyNoInteractions(storageService);
    }

    @Test
    void 반려동물_기본_정보를_여러_개_수정할_수_있다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                "나비",
                PetGender.FEMALE,
                LocalDate.of(2024, 1, 10),
                PetSpecies.CAT,
                "러시안 블루"
        );

        // when
        petService.updateMyPet(USER_ID, updateRequest, null);

        // then
        assertThat(pet.getName()).isEqualTo("나비");
        assertThat(pet.getGender()).isEqualTo(PetGender.FEMALE);
        assertThat(pet.getBirthDate())
                .isEqualTo(LocalDate.of(2024, 1, 10));
        assertThat(pet.getSpecies()).isEqualTo(PetSpecies.CAT);
        assertThat(pet.getBreed()).isEqualTo("러시안 블루");

        assertThat(pet.getProfileImageKey())
                .isEqualTo("pets/choco.jpg");

        verifyNoInteractions(storageService);
    }

    @Test
    void 등록된_반려동물이_없으면_수정할_수_없다() {
        // given
        when(petRepository.findByUserId(USER_ID))
                .thenReturn(Optional.empty());

        PetUpdateRequest updateRequest = createUpdateRequest(
                "콩이", null, null, null, null
        );

        // when & then
        assertThatThrownBy(() ->
                petService.updateMyPet(
                        USER_ID,
                        updateRequest,
                        null
                )
        ).isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.PET_NOT_FOUND);
                });

        verifyNoInteractions(storageService);
    }

    @Test
    void 잘못된_품종으로_수정하면_예외가_발생한다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                null,
                null,
                null,
                PetSpecies.DOG,
                "러시안 블루"
        );

        // when & then
        assertThatThrownBy(() ->
                petService.updateMyPet(
                        USER_ID,
                        updateRequest,
                        null
                )
        ).isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.INVALID_PET_BREED);
                });

        assertThat(pet.getBreed()).isEqualTo("말티즈");
        verifyNoInteractions(storageService);
    }

    @Test
    void 빈_이름으로_수정하면_예외가_발생한다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                "   ", null, null, null, null
        );

        // when & then
        assertThatThrownBy(() ->
                petService.updateMyPet(
                        USER_ID,
                        updateRequest,
                        null
                )
        ).isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.INVALID_INPUT);
                });

        assertThat(pet.getName()).isEqualTo("초코");
        verifyNoInteractions(storageService);
    }

    @Test
    void 미래_생년월일로_수정하면_예외가_발생한다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                null,
                null,
                LocalDate.now().plusDays(1),
                null,
                null
        );

        // when & then
        assertThatThrownBy(() ->
                petService.updateMyPet(
                        USER_ID,
                        updateRequest,
                        null
                )
        ).isInstanceOf(CustomException.class)
                .satisfies(exception -> {
                    CustomException customException =
                            (CustomException) exception;

                    assertThat(customException.getCustomErrorCode())
                            .isEqualTo(CustomErrorCode.INVALID_INPUT);
                });

        assertThat(pet.getBirthDate())
                .isEqualTo(LocalDate.of(2023, 5, 15));

        verifyNoInteractions(storageService);
    }

    @Test
    void 지원하지_않는_이미지로_수정하면_예외가_발생한다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                null, null, null, null, null
        );

        MockMultipartFile invalidImage = createImage(
                "choco.gif",
                "image/gif"
        );

        // when & then
        assertThatThrownBy(() ->
                petService.updateMyPet(
                        USER_ID,
                        updateRequest,
                        invalidImage
                )
        ).isInstanceOf(CustomException.class);

        assertThat(pet.getProfileImageKey())
                .isEqualTo("pets/choco.jpg");

        verifyNoInteractions(storageService);
    }

    @Test
    void 이미지_읽기에_실패하면_기존_이미지를_유지한다()
            throws IOException {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                null, null, null, null, null
        );

        MultipartFile invalidImage = mock(MultipartFile.class);

        when(invalidImage.isEmpty()).thenReturn(false);
        when(invalidImage.getSize()).thenReturn(100L);
        when(invalidImage.getContentType())
                .thenReturn("image/jpeg");

        when(invalidImage.getBytes())
                .thenThrow(new IOException("이미지 읽기 실패"));

        // when & then
        assertThatThrownBy(() ->
                petService.updateMyPet(
                        USER_ID,
                        updateRequest,
                        invalidImage
                )
        ).isInstanceOf(CustomException.class);

        assertThat(pet.getProfileImageKey())
                .isEqualTo("pets/choco.jpg");

        verifyNoInteractions(storageService);
    }

    @Test
    void 프로필_이미지만_수정할_수_있다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                null, null, null, null, null
        );

        MockMultipartFile newImage = createImage(
                "new-choco.png",
                "image/png"
        );

        TransactionSynchronizationManager.initSynchronization();

        try {
            // when
            petService.updateMyPet(
                    USER_ID,
                    updateRequest,
                    newImage
            );

            // then
            assertThat(pet.getName()).isEqualTo("초코");
            assertThat(pet.getGender()).isEqualTo(PetGender.MALE);
            assertThat(pet.getBreed()).isEqualTo("말티즈");

            assertThat(pet.getProfileImageKey())
                    .startsWith("pets/")
                    .endsWith(".png")
                    .isNotEqualTo("pets/choco.jpg");

            String newImageKey = pet.getProfileImageKey();

            verify(storageService).put(
                    eq(newImageKey),
                    any(byte[].class),
                    eq("image/png")
            );

            verify(petRepository).saveAndFlush(pet);

            // DB 커밋 성공 상황 시뮬레이션
            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();

            for (TransactionSynchronization synchronization : synchronizations) {
                synchronization.afterCommit();
                synchronization.afterCompletion(
                        TransactionSynchronization.STATUS_COMMITTED
                );
            }

            // 기존 이미지 삭제 확인
            verify(storageService).delete("pets/choco.jpg");

            // 새 이미지는 삭제하지 않아야 함
            verify(storageService, never()).delete(newImageKey);

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void 프로필_이미지를_수정하면_새_사진의_축소본을_저장하고_커밋_뒤_이전_사진과_축소본을_삭제한다() {
        // given
        Pet pet = createExistingPet();
        pet.updateProfileThumbnail("pets/choco-thumb.jpg");
        mockExistingPet(pet);
        when(thumbnailService.createProfileThumbnail(anyString(), any(byte[].class)))
                .thenAnswer(invocation -> ThumbnailKeys.of(invocation.getArgument(0)));

        TransactionSynchronizationManager.initSynchronization();

        try {
            // when
            petService.updateMyPet(USER_ID, createUpdateRequest(null, null, null, null, null),
                    createImage("new-choco.png", "image/png"));

            // then: 새 사진과 새 축소본 키가 저장된다
            String newImageKey = pet.getProfileImageKey();
            assertThat(newImageKey).isNotEqualTo("pets/choco.jpg");
            assertThat(pet.getProfileThumbnailKey()).isEqualTo(ThumbnailKeys.of(newImageKey));
            verify(thumbnailService).createProfileThumbnail(eq(newImageKey), any(byte[].class));

            // DB 커밋 성공 상황 시뮬레이션
            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
                synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            }

            // 이전 사진과 이전 축소본은 지우고, 새 것은 지우지 않는다
            verify(storageService).delete("pets/choco.jpg");
            verify(storageService).delete("pets/choco-thumb.jpg");
            verify(storageService, never()).delete(newImageKey);
            verify(storageService, never()).delete(ThumbnailKeys.of(newImageKey));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void 프로필_이미지를_수정할_때_축소본을_못_만들면_이전_축소본_키를_남기지_않는다() {
        // given
        Pet pet = createExistingPet();
        pet.updateProfileThumbnail("pets/choco-thumb.jpg");
        mockExistingPet(pet);
        when(thumbnailService.createProfileThumbnail(anyString(), any(byte[].class))).thenReturn(null);

        TransactionSynchronizationManager.initSynchronization();

        try {
            // when
            petService.updateMyPet(USER_ID, createUpdateRequest(null, null, null, null, null),
                    createImage("new-choco.png", "image/png"));

            // then
            assertThat(pet.getProfileImageKey()).isNotEqualTo("pets/choco.jpg");
            assertThat(pet.getProfileThumbnailKey()).isNull();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void 이미지만_빼고_수정하면_축소본은_그대로이다() {
        // given
        Pet pet = createExistingPet();
        pet.updateProfileThumbnail("pets/choco-thumb.jpg");
        mockExistingPet(pet);

        // when
        petService.updateMyPet(USER_ID, createUpdateRequest("콩이", null, null, null, null), null);

        // then
        assertThat(pet.getProfileThumbnailKey()).isEqualTo("pets/choco-thumb.jpg");
        verifyNoInteractions(thumbnailService);
    }

    @Test
    void 이미지_수정중_DB가_롤백되면_새_이미지의_축소본도_삭제한다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);
        when(thumbnailService.createProfileThumbnail(anyString(), any(byte[].class)))
                .thenAnswer(invocation -> ThumbnailKeys.of(invocation.getArgument(0)));

        TransactionSynchronizationManager.initSynchronization();

        try {
            petService.updateMyPet(USER_ID, createUpdateRequest("콩이", null, null, null, null),
                    createImage("new-choco.jpg", "image/jpeg"));
            String newImageKey = pet.getProfileImageKey();

            // DB 롤백 상황 시뮬레이션
            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }

            // then
            verify(storageService).delete(newImageKey);
            verify(storageService).delete(ThumbnailKeys.of(newImageKey));
            verify(storageService, never()).delete("pets/choco.jpg");
            verify(storageService, never()).delete("pets/choco-thumb.jpg");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void 이미지_수정중_DB가_롤백되면_새_이미지를_삭제한다() {
        // given
        Pet pet = createExistingPet();
        mockExistingPet(pet);

        PetUpdateRequest updateRequest = createUpdateRequest(
                "콩이", null, null, null, null
        );

        MockMultipartFile newImage = createImage(
                "new-choco.jpg",
                "image/jpeg"
        );

        TransactionSynchronizationManager.initSynchronization();

        try {
            // when
            petService.updateMyPet(
                    USER_ID,
                    updateRequest,
                    newImage
            );

            String newImageKey = pet.getProfileImageKey();

            // DB 롤백 상황 시뮬레이션
            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();

            for (TransactionSynchronization synchronization : synchronizations) {
                synchronization.afterCompletion(
                        TransactionSynchronization.STATUS_ROLLED_BACK
                );
            }

            // then
            verify(storageService).delete(newImageKey);

            // 기존 이미지는 삭제하지 않아야 함
            verify(storageService, never()).delete("pets/choco.jpg");

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
