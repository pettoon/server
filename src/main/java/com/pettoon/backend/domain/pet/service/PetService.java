package com.pettoon.backend.domain.pet.service;

import com.pettoon.backend.domain.pet.dto.PetCreateRequest;
import com.pettoon.backend.domain.pet.dto.PetCreateResponse;
import com.pettoon.backend.domain.pet.dto.PetDetailResponse;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PetService {

    private final PetRepository petRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;

    private static final Set<String> DOG_BREEDS = Set.of(
            "말티즈", "푸들", "포메라니안", "비숑 프리제",
            "시츄", "믹스", "기타"
    );

    private static final Set<String> CAT_BREEDS = Set.of(
            "코리안 숏헤어", "러시안 블루", "페르시안",
            "스코티시 폴드", "샴", "믹스", "기타"
    );

    @Transactional
    public PetCreateResponse createPet(
            Long userId,
            PetCreateRequest request,
            MultipartFile profileImage
    ) {

        // 1. 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.INVALID_ACCESS_TOKEN
                ));

        // 2. 중복 등록 확인
        if (petRepository.existsByUserId(userId)) {
            throw new CustomException(
                    CustomErrorCode.ALREADY_REGISTERED_PET
            );
        }

        // 3. 품종 검증
        validateBreed(request.species(), request.breed());

        // 4. 프로필 이미지 검증
        validateProfileImage(profileImage);

        // 5. 이미지 Key 생성
        String imageKey = createImageKey(profileImage);

        // 6. 이미지 업로드 및 DB 저장
        boolean uploaded = false;

        try {
            storageService.put(
                    imageKey,
                    profileImage.getBytes(),
                    profileImage.getContentType()
            );
            uploaded = true;

            Pet pet = Pet.create(
                    user,
                    request.name(),
                    request.species(),
                    request.breed(),
                    request.gender(),
                    request.birthDate(),
                    imageKey
            );

            Pet savedPet = petRepository.saveAndFlush(pet);

            return new PetCreateResponse(savedPet.getId());

        } catch (IOException e) {
            throw new CustomException(
                    CustomErrorCode.STORAGE_ERROR
            );

        } catch (RuntimeException e) {
            if (uploaded) {
                try {
                    storageService.delete(imageKey);
                } catch (RuntimeException cleanupException) {
                    e.addSuppressed(cleanupException);
                }
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public PetDetailResponse getMyPet(Long userId) {

        // 1. 로그인한 사용자의 반려동물 조회
        Pet pet = petRepository.findByUserId(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.PET_NOT_FOUND
                ));

        // 2. 생년월일을 기준으로 만 나이 계산
        int age = Period.between(
                pet.getBirthDate(),
                LocalDate.now()
        ).getYears();

        // 3. 프로필 이미지 조회 URL 생성
        String profileImageUrl =
                storageService.presignGet(pet.getProfileImageKey());

        // 4. 응답 DTO 반환
        return new PetDetailResponse(
                pet.getId(),
                pet.getName(),
                pet.getGender().name(),
                age,
                pet.getBirthDate().toString(),
                pet.getSpecies().name(),
                pet.getBreed(),
                profileImageUrl
        );
    }

    private void validateProfileImage(MultipartFile image) {

        if (image == null || image.isEmpty()) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT
            );
        }

        if (image.getSize() > MAX_IMAGE_SIZE) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT
            );
        }

        String contentType = image.getContentType();

        if (!"image/jpeg".equals(contentType)
                && !"image/png".equals(contentType)
                && !"image/webp".equals(contentType)) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT
            );
        }
    }

    private String createImageKey(MultipartFile image) {

        String extension = switch (image.getContentType()) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new CustomException(
                    CustomErrorCode.INVALID_INPUT
            );
        };

        return "pets/" + UUID.randomUUID() + extension;
    }

    private void validateBreed(PetSpecies species, String breed) {

        if (species == PetSpecies.OTHER) {
            if (breed != null && !breed.isBlank()
                    && !breed.equals("기타")) {
                throw new CustomException(
                        CustomErrorCode.INVALID_PET_BREED
                );
            }
            return;
        }

        if (breed == null || breed.isBlank()) {
            throw new CustomException(
                    CustomErrorCode.INVALID_PET_BREED
            );
        }

        Set<String> allowedBreeds =
                species == PetSpecies.DOG
                        ? DOG_BREEDS
                        : CAT_BREEDS;

        if (!allowedBreeds.contains(breed)) {
            throw new CustomException(
                    CustomErrorCode.INVALID_PET_BREED
            );
        }
    }
}