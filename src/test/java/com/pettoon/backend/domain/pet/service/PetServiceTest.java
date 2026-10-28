
package com.pettoon.backend.domain.pet.service;

import com.pettoon.backend.domain.pet.dto.PetCreateRequest;
import com.pettoon.backend.domain.pet.dto.PetCreateResponse;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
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

    @Test
    void 프로필_이미지가_없으면_예외가_발생한다() {
        // given
        mockExistingUser();

        // when & then
        assertThatThrownBy(() ->
                petService.createPet(
                        USER_ID,
                        request,
                        null
                )
        ).isInstanceOf(CustomException.class);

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
}
