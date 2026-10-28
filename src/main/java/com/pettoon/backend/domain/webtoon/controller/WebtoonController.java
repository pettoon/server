package com.pettoon.backend.domain.webtoon.controller;

import com.pettoon.backend.domain.webtoon.dto.FavoriteResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryResponse;
import com.pettoon.backend.domain.webtoon.dto.GalleryScope;
import com.pettoon.backend.domain.webtoon.dto.WebtoonByDateResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonCalendarResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonContentUpdateRequest;
import com.pettoon.backend.domain.webtoon.dto.WebtoonDetailResponse;
import com.pettoon.backend.domain.webtoon.dto.WebtoonSaveRequest;
import com.pettoon.backend.domain.webtoon.dto.WebtoonSaveResponse;
import com.pettoon.backend.domain.webtoon.service.WebtoonDeleteService;
import com.pettoon.backend.domain.webtoon.service.WebtoonSaveService;
import com.pettoon.backend.domain.webtoon.service.WebtoonService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Tag(name = "Webtoon", description = "홈·캘린더·만화 상세 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/webtoons")
public class WebtoonController {

    private final WebtoonService webtoonService;
    private final WebtoonSaveService webtoonSaveService;
    private final WebtoonDeleteService webtoonDeleteService;

    @Operation(
            summary = "만화 삭제",
            description = "내 만화를 지웁니다. 그 만화로 올린 스토리와 스토리의 좋아요·댓글도 함께 지워지고, "
                    + "앨범에서도 빠지며, 이미지 파일도 정리됩니다. 되돌릴 수 없습니다. "
                    + "삭제 전 알럿에 쓸 스토리 수는 만화 상세의 linkedStoryCount로 알 수 있습니다."
    )
    @ApiResponse(responseCode = "200", description = "삭제 성공")
    @ApiResponse(responseCode = "404", description = "내 만화가 아님")
    @DeleteMapping("/{webtoonId}")
    public ResponseEntity<BaseResponse<Void>> delete(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId
    ) {
        webtoonDeleteService.delete(userId, webtoonId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }

    @Operation(
            summary = "일기 저장",
            description = "완성된 생성 건(generationId)을 그날의 만화로 저장합니다. 기록 날짜는 생성 건의 날짜이고, "
                    + "content를 생략하면 만들 때 쓴 상황 설명을 씁니다. 같은 날짜의 만화가 있으면 409(4015)와 "
                    + "linkedStoryCount를 돌려주고, replaceExisting=true로 다시 요청하면 기존 만화와 연결된 스토리"
                    + "(좋아요·댓글 포함)를 함께 지우고 저장합니다."
    )
    @ApiResponse(responseCode = "200", description = "저장 성공")
    @ApiResponse(responseCode = "400", description = "사용할 수 없는 태그 (4016)")
    @ApiResponse(responseCode = "404", description = "내 생성 내역이 아님 (4011)")
    @ApiResponse(responseCode = "409", description = "완성 전(4013), 이미 저장함(4014), 같은 날짜의 만화가 있음(4015)")
    @PostMapping
    public ResponseEntity<BaseResponse<WebtoonSaveResponse>> save(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody WebtoonSaveRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonSaveService.save(userId, request)));
    }

    @Operation(
            summary = "갤러리 목록 조회",
            description = "내 만화를 최신 날짜 순으로 조회합니다. scope로 전체/즐겨찾기를, albumId로 앨범을 고를 수 있고, "
                    + "cursor(이전 응답의 nextCursor)와 size로 이어서 읽습니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "404", description = "앨범을 찾을 수 없음")
    @GetMapping
    public ResponseEntity<BaseResponse<GalleryResponse>> getGallery(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "조회 범위 (ALL=전체, FAVORITES=즐겨찾기). 생략하면 ALL", example = "ALL")
            @RequestParam(defaultValue = "ALL") GalleryScope scope,

            @Parameter(description = "이 앨범에 담긴 만화만 조회 (생략하면 앨범 구분 없음)")
            @RequestParam(required = false) Long albumId,

            @Parameter(description = "이전 응답의 nextCursor (첫 조회 시 생략)", example = "2026-10-20")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate cursor,

            @Parameter(description = "한 번에 가져올 개수 (1~50, 기본 20)", example = "20")
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(BaseResponse.success(
                webtoonService.getGallery(userId, scope, albumId, cursor, size)));
    }

    @Operation(
            summary = "날짜별 만화 조회",
            description = "선택한 날짜의 내 만화를 조회합니다. 그 날짜에 만화가 없으면 webtoon이 null입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/by-date")
    public ResponseEntity<BaseResponse<WebtoonByDateResponse>> getByDate(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "조회할 날짜 (yyyy-MM-dd)", example = "2026-10-28", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.getByDate(userId, date)));
    }

    @Operation(
            summary = "캘린더 조회",
            description = "from~to(양끝 포함, 최대 62일) 사이에 만화가 있는 날을 날짜순으로 돌려줍니다. "
                    + "monthCount는 from이 속한 달의 만화 수, totalCount는 전체 만화 수입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/calendar")
    public ResponseEntity<BaseResponse<WebtoonCalendarResponse>> getCalendar(
            @AuthenticationPrincipal Long userId,

            @Parameter(description = "시작 날짜 (yyyy-MM-dd)", example = "2026-10-01", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,

            @Parameter(description = "끝 날짜 (yyyy-MM-dd)", example = "2026-10-31", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.getCalendar(userId, from, to)));
    }

    @Operation(
            summary = "만화 상세 조회",
            description = "내 만화의 컷, 일기 문구, 해시태그, 원본 사진, 담긴 앨범, 연결된 스토리 수를 조회합니다. "
                    + "남의 만화나 없는 만화는 404입니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "404", description = "만화를 찾을 수 없음")
    @GetMapping("/{webtoonId}")
    public ResponseEntity<BaseResponse<WebtoonDetailResponse>> getDetail(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.getDetail(userId, webtoonId)));
    }

    @Operation(summary = "즐겨찾기 켜기", description = "내 만화를 즐겨찾기에 넣습니다. 이미 즐겨찾기여도 같은 결과입니다.")
    @ApiResponse(responseCode = "200", description = "처리 성공")
    @ApiResponse(responseCode = "404", description = "만화를 찾을 수 없음")
    @PutMapping("/{webtoonId}/favorite")
    public ResponseEntity<BaseResponse<FavoriteResponse>> addFavorite(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.setFavorite(userId, webtoonId, true)));
    }

    @Operation(summary = "즐겨찾기 끄기", description = "내 만화를 즐겨찾기에서 뺍니다. 이미 아니어도 같은 결과입니다.")
    @ApiResponse(responseCode = "200", description = "처리 성공")
    @ApiResponse(responseCode = "404", description = "만화를 찾을 수 없음")
    @DeleteMapping("/{webtoonId}/favorite")
    public ResponseEntity<BaseResponse<FavoriteResponse>> removeFavorite(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId
    ) {
        return ResponseEntity.ok(BaseResponse.success(webtoonService.setFavorite(userId, webtoonId, false)));
    }

    @Operation(
            summary = "일기 문구 수정",
            description = "내 만화의 일기 문구(최대 100자)를 수정합니다. 기록 날짜는 바뀌지 않습니다."
    )
    @ApiResponse(responseCode = "200", description = "수정 성공")
    @ApiResponse(responseCode = "404", description = "만화를 찾을 수 없음")
    @PatchMapping("/{webtoonId}")
    public ResponseEntity<BaseResponse<WebtoonDetailResponse>> updateContent(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long webtoonId,
            @Valid @RequestBody WebtoonContentUpdateRequest request
    ) {
        return ResponseEntity.ok(
                BaseResponse.success(webtoonService.updateContent(userId, webtoonId, request.content()))
        );
    }
}
