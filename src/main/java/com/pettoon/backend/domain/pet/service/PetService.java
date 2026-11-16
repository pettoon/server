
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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PetService {

    private final PetRepository petRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    private final ImageThumbnailService thumbnailService;

    private static final long MAX_IMAGE_SIZE = 5 * 1024 * 1024;

    private static final Set<String> DOG_BREEDS = Set.of(
            "말티즈", "푸들", "포메라니안", "비숑 프리제",
            "시츄", "믹스", "기타"
    );

    private static final Set<String> CAT_BREEDS = Set.of(
            "코리안 숏헤어", "러시안 블루", "페르시안",
            "스코티시 폴드", "샴", "믹스", "기타"
    );

    // 반려동물 등록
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

        // 4. 프로필 이미지가 있을 때만 검증
        String imageKey = null;
        byte[] imageBytes = null;

        if (profileImage != null) {
            validateProfileImage(profileImage);
            imageKey = createImageKey(profileImage);

            try {
                imageBytes = profileImage.getBytes();
            } catch (IOException e) {
                throw new CustomException(
                        CustomErrorCode.STORAGE_ERROR
                );
            }
        }

        // 5. 프로필 이미지가 있을 때만 업로드
        boolean uploaded = false;

        try {
            if (profileImage != null) {
                storageService.put(
                        imageKey,
                        imageBytes,
                        profileImage.getContentType()
                );
                uploaded = true;
            }

            // 6. 반려동물 엔티티 생성
            Pet pet = Pet.create(
                    user,
                    request.name(),
                    request.species(),
                    request.breed(),
                    request.gender(),
                    request.birthDate(),
                    imageKey
            );

            // 목록 화면용 축소본. 만들지 못해도 등록은 그대로 성공하고, 그때는 목록에 원본이 나간다.
            if (imageKey != null) {
                pet.updateProfileThumbnail(thumbnailService.createProfileThumbnail(imageKey, imageBytes));
            }

            // 7. DB 저장
            Pet savedPet = petRepository.saveAndFlush(pet);

            return new PetCreateResponse(savedPet.getId());

        } catch (RuntimeException e) {
            if (uploaded) {
                try {
                    storageService.delete(imageKey);
                } catch (RuntimeException cleanupException) {
                    e.addSuppressed(cleanupException);
                }
                deleteThumbnailQuietly(imageKey);
            }

            throw e;
        }
    }

    // 내 반려동물 조회
    @Transactional(readOnly = true)
    public PetDetailResponse getMyPet(Long userId) {

        // 1. 로그인한 사용자의 반려동물 조회
        Pet pet = petRepository.findByUserId(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.PET_NOT_FOUND
                ));

        // 2. 생년월일이 있을 때만 만 나이 계산
        Integer age = pet.getBirthDate() != null
                ? Period.between(
                pet.getBirthDate(),
                LocalDate.now()
        ).getYears()
                : null;

        // 3. 프로필 이미지가 있을 때만 조회 URL 생성
        String profileImageUrl = pet.getProfileImageKey() != null
                ? storageService.presignGet(pet.getProfileImageKey())
                : null;

        // 4. 응답 DTO 반환
        return new PetDetailResponse(
                pet.getId(),
                pet.getName(),
                pet.getGender().name(),
                age,
                pet.getBirthDate() != null
                        ? pet.getBirthDate().toString()
                        : null,
                pet.getSpecies().name(),
                pet.getBreed(),
                profileImageUrl
        );
    }

    // 내 반려동물 정보 수정
    @Transactional
    public void updateMyPet(
            Long userId,
            PetUpdateRequest request,
            MultipartFile profileImage
    ) {

        // 1. 로그인한 사용자의 반려동물 조회
        Pet pet = petRepository.findByUserId(userId)
                .orElseThrow(() -> new CustomException(
                        CustomErrorCode.PET_NOT_FOUND
                ));

        // 2. 변경 후 최종 정보 계산
        String name = request.name() != null
                ? request.name()
                : pet.getName();

        PetGender gender = request.gender() != null
                ? request.gender()
                : pet.getGender();

        LocalDate birthDate = request.birthDate() != null
                ? request.birthDate()
                : pet.getBirthDate();

        PetSpecies species = request.species() != null
                ? request.species()
                : pet.getSpecies();

        String breed = request.breed() != null
                ? request.breed()
                : pet.getBreed();

        // 3. 최종 정보 검증
        if (name.isBlank()
                || name.length() > 50
                || (birthDate != null && birthDate.isAfter(LocalDate.now()))) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT
            );
        }

        if (breed != null && breed.length() > 100) {
            throw new CustomException(
                    CustomErrorCode.INVALID_INPUT
            );
        }

        validateBreed(species, breed);

        // 4. 이미지 변경이 없다면 기본 정보만 수정
        if (profileImage == null) {
            pet.update(
                    name,
                    gender,
                    birthDate,
                    species,
                    breed
            );
            return;
        }

        // 5. 새 이미지 검증
        validateProfileImage(profileImage);

        String oldImageKey = pet.getProfileImageKey();
        String newImageKey = createImageKey(profileImage);

        // 6. 이미지 파일 읽기
        byte[] imageBytes;

        try {
            imageBytes = profileImage.getBytes();
        } catch (IOException e) {
            throw new CustomException(
                    CustomErrorCode.STORAGE_ERROR
            );
        }

        // 7. 트랜잭션 동기화 상태 확인
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException(
                    "이미지 수정에는 활성 트랜잭션이 필요합니다."
            );
        }

        // 8. 새 이미지 업로드
        storageService.put(
                newImageKey,
                imageBytes,
                profileImage.getContentType()
        );

        // 목록 화면용 축소본. 만들지 못해도 수정은 그대로 성공하고, 그때는 목록에 원본이 나간다.
        String newThumbnailKey = thumbnailService.createProfileThumbnail(newImageKey, imageBytes);

        // 9. 트랜잭션 완료 시 이미지 정리
        try {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {

                        @Override
                        public void afterCommit() {
                            // DB 커밋 성공 후 기존 이미지 삭제
                            try {
                                storageService.delete(oldImageKey);
                            } catch (RuntimeException e) {
                                log.error(
                                        "기존 반려동물 이미지 삭제 실패 key={}",
                                        oldImageKey,
                                        e
                                );
                            }
                            deleteThumbnailQuietly(oldImageKey);
                        }

                        @Override
                        public void afterCompletion(int status) {
                            // DB 롤백 시 신규 이미지 삭제
                            if (status != STATUS_COMMITTED) {
                                try {
                                    storageService.delete(newImageKey);
                                } catch (RuntimeException e) {
                                    log.error(
                                            "롤백 후 신규 이미지 삭제 실패 key={}",
                                            newImageKey,
                                            e
                                    );
                                }
                                deleteThumbnailQuietly(newImageKey);
                            }
                        }
                    }
            );

        } catch (RuntimeException e) {
            // 콜백 등록 실패 시 신규 이미지 삭제
            try {
                storageService.delete(newImageKey);
            } catch (RuntimeException cleanupException) {
                e.addSuppressed(cleanupException);
            }
            deleteThumbnailQuietly(newImageKey);

            throw e;
        }

        // 10. 반려동물 기본 정보 수정
        pet.update(
                name,
                gender,
                birthDate,
                species,
                breed
        );

        // 11. 프로필 이미지 Key 수정 (이전 축소본 키는 updateProfileImage가 비운다)
        pet.updateProfileImage(newImageKey);
        pet.updateProfileThumbnail(newThumbnailKey);

        // 12. DB 변경 사항 반영
        petRepository.saveAndFlush(pet);
    }

    /** 이미지의 축소본 파일을 지운다. 축소본이 없어도(원래 만들지 못한 경우) 문제없고, 실패해도 로그만 남긴다. */
    private void deleteThumbnailQuietly(String imageKey) {
        String thumbnailKey = ThumbnailKeys.of(imageKey);
        if (thumbnailKey == null) {
            return;
        }
        try {
            storageService.delete(thumbnailKey);
        } catch (RuntimeException e) {
            log.warn("반려동물 이미지 축소본 삭제 실패 key={}", thumbnailKey);
        }
    }

    // 프로필 이미지 검증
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

    // 이미지 Key 생성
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

    // 반려동물 종류별 품종 검증
    private void validateBreed(PetSpecies species, String breed) {

        // 품종은 선택 항목이므로 null 허용
        if (breed == null) {
            return;
        }

        // 빈 문자열은 허용하지 않음
        if (breed.isBlank()) {
            throw new CustomException(
                    CustomErrorCode.INVALID_PET_BREED
            );
        }

        // OTHER인 경우 '기타'만 허용
        if (species == PetSpecies.OTHER) {
            if (!breed.equals("기타")) {
                throw new CustomException(
                        CustomErrorCode.INVALID_PET_BREED
                );
            }
            return;
        }

        // 종류별 허용 품종 확인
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
