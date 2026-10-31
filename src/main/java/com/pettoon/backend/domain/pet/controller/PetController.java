package com.pettoon.backend.domain.pet.controller;

import com.pettoon.backend.domain.follow.service.FollowService;
import com.pettoon.backend.domain.pet.dto.PetCreateRequest;
import com.pettoon.backend.domain.pet.dto.PetCreateResponse;
import com.pettoon.backend.domain.pet.dto.PetDetailResponse;
import com.pettoon.backend.domain.pet.dto.PetUpdateRequest;
import com.pettoon.backend.domain.pet.service.PetService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Pet", description = "반려동물 관리 및 팔로우 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/pets")
public class PetController {

    private final PetService petService;
    private final FollowService followService;

    @Operation(
            summary = "반려동물 등록",
            description = "반려동물 정보를 등록합니다. 생일, 품종, 프로필 사진은 선택 항목입니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "반려동물 등록 성공"
    )
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BaseResponse<PetCreateResponse>> createPet(
            @AuthenticationPrincipal Long userId,

            @Valid
            @Parameter(
                    description = "반려동물 등록 정보",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE
                    )
            )
            @RequestPart("request") PetCreateRequest request,

            @Parameter(description = "반려동물 프로필 이미지 (선택)")
            @RequestPart(
                    value = "profileImage",
                    required = false
            ) MultipartFile profileImage
    ) {
        PetCreateResponse response =
                petService.createPet(userId, request, profileImage);

        return ResponseEntity.ok(BaseResponse.success(response));
    }

    @Operation(
            summary = "반려동물 정보 조회",
            description = "로그인한 사용자의 반려동물 정보를 조회합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "반려동물 정보 조회 성공"
    )
    @GetMapping("/me")
    public ResponseEntity<BaseResponse<PetDetailResponse>> getMyPet(
            @AuthenticationPrincipal Long userId
    ) {
        PetDetailResponse response = petService.getMyPet(userId);

        return ResponseEntity.ok(BaseResponse.success(response));
    }


    @Operation(
            summary = "반려동물 정보 수정",
            description = "로그인한 사용자의 반려동물 기본 정보와 프로필 사진을 수정합니다. "
                    + "전달하지 않은 기본 정보는 기존 값을 유지하며, "
                    + "프로필 사진을 전달하지 않으면 기존 사진을 유지합니다."
    )
    @ApiResponse(
            responseCode = "200",
            description = "반려동물 정보 수정 성공"
    )
    @PatchMapping(
            value = "/me",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<BaseResponse<Void>> updateMyPet(
            @AuthenticationPrincipal Long userId,

            @Valid
            @Parameter(
                    description = "반려동물 수정 정보",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE
                    )
            )
            @RequestPart("request") PetUpdateRequest request,

            @Parameter(description = "변경할 프로필 이미지 (선택)")
            @RequestPart(
                    value = "profileImage",
                    required = false
            ) MultipartFile profileImage
    ) {
        petService.updateMyPet(userId, request, profileImage);

        return ResponseEntity.ok(BaseResponse.success(null));
    }


    @Operation(
            summary = "팔로우",
            description = "지정한 반려동물의 사용자를 팔로우합니다."
    )
    @ApiResponse(responseCode = "200", description = "팔로우 성공")
    @PostMapping("/{petId}/follow")
    public ResponseEntity<BaseResponse<Void>> followPet(
            @AuthenticationPrincipal Long userId,

            @Parameter(
                    description = "팔로우할 반려동물 ID",
                    example = "1",
                    required = true
            )
            @PathVariable Long petId
    ) {
        followService.follow(userId, petId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }

    @Operation(
            summary = "언팔로우",
            description = "지정한 반려동물의 사용자에 대한 팔로우를 취소합니다."
    )
    @ApiResponse(responseCode = "200", description = "언팔로우 성공")
    @DeleteMapping("/{petId}/follow")
    public ResponseEntity<BaseResponse<Void>> unfollowPet(
            @AuthenticationPrincipal Long userId,

            @Parameter(
                    description = "언팔로우할 반려동물 ID",
                    example = "1",
                    required = true
            )
            @PathVariable Long petId
    ) {
        followService.unfollow(userId, petId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }


    private <T> ResponseEntity<BaseResponse<T>> notImplemented() {
        return ResponseEntity
                .status(HttpStatus.NOT_IMPLEMENTED)
                .body(BaseResponse.fail(
                        501,
                        "아직 구현되지 않은 API입니다."
                ));
    }
}