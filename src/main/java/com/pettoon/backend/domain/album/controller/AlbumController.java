package com.pettoon.backend.domain.album.controller;

import com.pettoon.backend.domain.album.dto.AlbumCreateRequest;
import com.pettoon.backend.domain.album.dto.AlbumListResponse;
import com.pettoon.backend.domain.album.dto.AlbumResponse;
import com.pettoon.backend.domain.album.dto.AlbumUpdateRequest;
import com.pettoon.backend.domain.album.dto.AlbumWebtoonsRequest;
import com.pettoon.backend.domain.album.dto.AlbumWebtoonsResponse;
import com.pettoon.backend.domain.album.service.AlbumService;
import com.pettoon.backend.global.common.BaseResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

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
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Album", description = "앨범 API")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/albums")
public class AlbumController {

    private final AlbumService albumService;

    @Operation(
            summary = "앨범 목록 조회",
            description = "내 앨범을 최근에 만든 순으로, 전체 만화 수와 즐겨찾기 수와 함께 조회합니다."
    )
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping
    public ResponseEntity<BaseResponse<AlbumListResponse>> getAlbums(
            @AuthenticationPrincipal Long userId
    ) {
        return ResponseEntity.ok(BaseResponse.success(albumService.getAlbums(userId)));
    }

    @Operation(
            summary = "앨범 만들기",
            description = "앨범을 만들고 webtoonIds의 내 만화를 담습니다. webtoonIds는 생략해도 됩니다."
    )
    @ApiResponse(responseCode = "200", description = "생성 성공")
    @ApiResponse(responseCode = "404", description = "담으려는 만화 중 내 만화가 아닌 것이 있음")
    @PostMapping
    public ResponseEntity<BaseResponse<AlbumResponse>> create(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody AlbumCreateRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(
                albumService.create(userId, request.name(), request.webtoonIds())));
    }

    @Operation(
            summary = "앨범 이름·표지 수정",
            description = "내 앨범의 이름과 표지를 수정합니다. 보낸 항목만 바뀌고, name과 coverWebtoonId를 둘 다 생략하면 400입니다. "
                    + "coverWebtoonId는 이 앨범에 담긴 만화여야 합니다. 표지로 지정한 만화를 앨범에서 빼면 "
                    + "표지는 가장 최근 만화로 돌아갑니다."
    )
    @ApiResponse(responseCode = "200", description = "수정 성공")
    @ApiResponse(responseCode = "400", description = "name과 coverWebtoonId가 모두 없음, 이름이 비었음, 또는 앨범에 담기지 않은 만화(WEBTOON_NOT_IN_ALBUM, 5002)")
    @ApiResponse(responseCode = "404", description = "앨범을 찾을 수 없음")
    @PatchMapping("/{albumId}")
    public ResponseEntity<BaseResponse<AlbumResponse>> update(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long albumId,
            @Valid @RequestBody AlbumUpdateRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(
                albumService.update(userId, albumId, request.name(), request.coverWebtoonId())));
    }

    @Operation(summary = "앨범 삭제", description = "내 앨범을 지웁니다. 담긴 만화는 남고 앨범과의 연결만 지워집니다.")
    @ApiResponse(responseCode = "200", description = "삭제 성공")
    @ApiResponse(responseCode = "404", description = "앨범을 찾을 수 없음")
    @DeleteMapping("/{albumId}")
    public ResponseEntity<BaseResponse<Void>> delete(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long albumId
    ) {
        albumService.delete(userId, albumId);

        return ResponseEntity.ok(BaseResponse.success(null));
    }

    @Operation(
            summary = "앨범에 담긴 만화 바꾸기",
            description = "앨범에 담긴 만화를 webtoonIds 목록으로 통째로 바꿉니다. 목록에 없는 만화는 앨범에서 빠지고, "
                    + "새로 있는 만화는 담깁니다. 빈 목록이면 모두 빠집니다."
    )
    @ApiResponse(responseCode = "200", description = "변경 성공")
    @ApiResponse(responseCode = "404", description = "앨범을 찾을 수 없거나, 내 만화가 아닌 것이 있음")
    @PutMapping("/{albumId}/webtoons")
    public ResponseEntity<BaseResponse<AlbumWebtoonsResponse>> replaceWebtoons(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long albumId,
            @Valid @RequestBody AlbumWebtoonsRequest request
    ) {
        return ResponseEntity.ok(BaseResponse.success(
                albumService.replaceWebtoons(userId, albumId, request.webtoonIds())));
    }
}
