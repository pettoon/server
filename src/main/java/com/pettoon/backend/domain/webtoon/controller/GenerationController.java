package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.GenerationCreateRequest;
import com.pettoon.backend.domain.webtoon.dto.GenerationCreateResponse;
import com.pettoon.backend.domain.webtoon.dto.GenerationDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.GenerationStatusResponse;
import com.pettoon.backend.domain.webtoon.dto.RevisionCreateRequest;
import com.pettoon.backend.domain.webtoon.dto.RevisionSelectRequest;
import com.pettoon.backend.domain.webtoon.dto.RevisionSelectResponse;
import com.pettoon.backend.domain.webtoon.service.RevisionSelectService;
import com.pettoon.backend.domain.webtoon.service.GenerationCancelService;
import com.pettoon.backend.domain.webtoon.service.RevisionService;
import com.pettoon.backend.domain.webtoon.service.GenerationQueryService;
import com.pettoon.backend.domain.webtoon.service.GenerationService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Webtoon", description = "만화 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/webtoon-generations")
public class GenerationController {

    private final GenerationService generationService;
    private final GenerationQueryService generationQueryService;
    private final GenerationCancelService generationCancelService;
    private final RevisionService revisionService;
    private final RevisionSelectService revisionSelectService;

    @Operation(
            summary = "수정 결과 선택",
            description = "수정(E-1) 결과를 보고 사용할 이미지를 정합니다. use=AFTER(수정 후)이면 원래 생성 건의 결과를 수정본으로 "
                    + "바꾸고(이미 저장된 만화면 만화 이미지도), BEFORE(수정 전)이면 수정본을 버립니다. 한 번 정하면 "
                    + "되돌릴 수 없고, 같은 선택을 다시 보내면 그대로 성공합니다. 응답의 generationId는 원래 생성 건이고, "
                    + "저장 전(만화 만들기 중)이면 이어서 이 ID로 일기 저장(D-4)을 하며 webtoon은 null입니다. "
                    + "경로의 ID는 수정 건의 generationId입니다."
    )
    @ApiResponse(responseCode = "200", description = "선택 반영됨")
    @ApiResponse(responseCode = "404", description = "내 수정 건이 아님 (4011)")
    @ApiResponse(responseCode = "409", description = "수정이 아직 끝나지 않음(4013), 이미 반대로 선택함(4019)")
    @PostMapping("/{revisionId}/select")
    public ResponseEntity<BaseResponse<RevisionSelectResponse>> selectRevision(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long revisionId,
            @Valid @RequestBody RevisionSelectRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(revisionSelectService.select(userId, revisionId, request.use())));
    }

    @Operation(
            summary = "만화 컷 수정 요청",
            description = "완성된 생성 건의 컷 하나(cutIndex)를 새 내용(prompt)으로 다시 만듭니다. 생성 건당 1회만 가능하고 "
                    + "하루·월 횟수에 포함됩니다. revisionType이 SOURCE_IMAGE(원본 이미지 변경 후 수정)이면 그 컷의 원본 "
                    + "사진을, COMPLETED_RESULT(완성된 결과에서 수정)이면 완성된 결과만 AI에 보냅니다. "
                    + "SOURCE_IMAGE에서 사진을 새로 올렸다면(B-2 WEBTOON_SOURCE) sourceImageKey로 보내면 그 사진으로 다시 그리고, "
                    + "수정 후(POST /{revisionId}/select, AFTER)를 고르면 그 컷의 원본 사진이 새 사진으로 바뀝니다. "
                    + "새 generationId를 돌려주고, 앞의 생성 폴링(GET /webtoon-generations/{id})으로 결과를 받습니다. "
                    + "다른 두 컷은 그대로이고 고친 컷만 바뀐 3컷이 결과로 옵니다."
    )
    @ApiResponse(responseCode = "200", description = "수정 시작 (status=PROCESSING)")
    @ApiResponse(responseCode = "400", description = "잘못된 입력, 새 사진을 COMPLETED_RESULT와 함께 보냄, 이미 쓰는 원본 사진을 보냄, "
            + "내 사진이 아닌 키·올라오지 않은 사진(1006), 읽을 수 없는 사진")
    @ApiResponse(responseCode = "404", description = "내 생성 건이 아님 (4011)")
    @ApiResponse(responseCode = "409", description = "완성 전(4013), 이미 수정함(4017), 수정한 결과는 다시 수정 불가(4018)")
    @ApiResponse(responseCode = "422", description = "새 사진이 동물 사진이 아님 (4002, data.invalidCuts), 수정 설명에 사용할 수 없는 표현이 있음 (4020)")
    @ApiResponse(responseCode = "502", description = "새 사진을 확인하지 못함 (4010)")
    @ApiResponse(responseCode = "429", description = "하루(4003)·월(4004) 한도 초과 또는 단시간 과다 요청(4005)")
    @ApiResponse(responseCode = "503", description = "서비스 월 예산 초과(4006) 또는 처리 대기열이 가득 참(4009)")
    @PostMapping("/{generationId}/revisions")
    public ResponseEntity<BaseResponse<GenerationCreateResponse>> createRevision(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long generationId,
            @Valid @RequestBody RevisionCreateRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(revisionService.create(userId, generationId, request)));
    }

    @Operation(
            summary = "만화 생성 중단",
            description = "처리 중인 생성을 중단합니다(status=CANCELED). 이미지 생성 API를 아직 호출하기 전이면 오늘·이번 달 "
                    + "횟수에서 빠지고, 이미 호출 중이면 횟수에 남습니다. 이미 중단된 건은 그대로 CANCELED를 돌려줍니다."
    )
    @ApiResponse(responseCode = "200", description = "중단됨")
    @ApiResponse(responseCode = "404", description = "내 생성 내역이 아님 (4011)")
    @ApiResponse(responseCode = "409", description = "이미 성공 또는 실패로 끝남 (4012)")
    @PostMapping("/{generationId}/cancel")
    public ResponseEntity<BaseResponse<GenerationStatusResponse>> cancel(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long generationId
    ) {
        return ResponseEntity.ok(BaseResponse.success(generationCancelService.cancel(userId, generationId)));
    }

    @Operation(
            summary = "만화 생성 상태 조회",
            description = "생성 중 화면이 폴링하는 API입니다. status가 SUCCEEDED이면 cuts에 컷 1~3의 임시 이미지 주소가, "
                    + "FAILED이면 errorMessage가 채워집니다. PROCESSING일 때 stage로 진행 문구를 고를 수 있습니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "404", description = "내 생성 내역이 아님 (4011)")
    @GetMapping("/{generationId}")
    public ResponseEntity<BaseResponse<GenerationDetailResponse>> getDetail(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long generationId
    ) {
        return ResponseEntity.ok(BaseResponse.success(generationQueryService.getDetail(userId, generationId)));
    }

    @Operation(
            summary = "만화 생성 요청",
            description = "B-2로 올린 사진 3장(sourceImageKeys)과 그림체로 3컷 만화 생성을 시작합니다. "
                    + "동물 사진인지 확인한 뒤 바로 generationId를 돌려주고, 만화는 뒤에서 만들어집니다. "
                    + "기록 날짜는 요청한 날(한국 시간)로 정해집니다. 웹툰 상세의 재생성이면 replaceWebtoonId에 바꿀 만화 ID를 "
                    + "보내고, 기록 날짜는 그 만화의 날짜가 됩니다(과거 날짜 가능). 기존 만화는 일기 저장(POST /api/webtoons)에서 "
                    + "replaceExisting=true로 저장할 때 지워집니다."
    )
    @ApiResponse(responseCode = "200", description = "생성 시작 (status=PROCESSING)")
    @ApiResponse(responseCode = "400", description = "잘못된 입력, 내 사진이 아닌 키, 읽을 수 없는 사진")
    @ApiResponse(responseCode = "404", description = "반려동물이 등록되지 않음 (4007), 바꿀 만화가 내 만화가 아님 (4001)")
    @ApiResponse(responseCode = "422", description = "동물 사진이 아닌 컷이 있음 (4002, data.invalidCuts), 상황 설명에 사용할 수 없는 표현이 있음 (4020)")
    @ApiResponse(responseCode = "429", description = "하루(4003)·월(4004) 한도 초과 또는 단시간 과다 요청(4005)")
    @ApiResponse(responseCode = "503", description = "서비스 월 예산 초과(4006) 또는 처리 대기열이 가득 참(4009)")
    @PostMapping
    public ResponseEntity<BaseResponse<GenerationCreateResponse>> create(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody GenerationCreateRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(generationService.create(userId, request)));
    }
}
