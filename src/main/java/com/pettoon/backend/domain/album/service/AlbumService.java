package com.pettoon.backend.domain.album.service;

import com.pettoon.backend.domain.album.dto.AlbumListResponse;
import com.pettoon.backend.domain.album.dto.AlbumResponse;
import com.pettoon.backend.domain.album.dto.AlbumWebtoonsResponse;
import com.pettoon.backend.domain.album.entity.Album;
import com.pettoon.backend.domain.album.entity.AlbumWebtoon;
import com.pettoon.backend.domain.album.repository.AlbumRepository;
import com.pettoon.backend.domain.album.repository.AlbumWebtoonRepository;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AlbumService {

    private final AlbumRepository albumRepository;
    private final AlbumWebtoonRepository albumWebtoonRepository;
    private final WebtoonRepository webtoonRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    /** G-2. 내 앨범 목록과 전체·즐겨찾기 만화 수 */
    public AlbumListResponse getAlbums(Long userId) {
        List<Album> albums = albumRepository.findByUser_IdOrderByIdDesc(userId);

        Map<Long, Long> counts = albumWebtoonRepository.countByAlbum(userId).stream()
                .collect(Collectors.toMap(
                        AlbumWebtoonRepository.AlbumCount::getAlbumId,
                        AlbumWebtoonRepository.AlbumCount::getWebtoonCount
                ));

        // 최신 날짜 순으로 읽으므로 앨범마다 처음 나온 항목이 가장 최근 만화다
        Map<Long, List<CoverRef>> coversByAlbum = new HashMap<>();
        for (AlbumWebtoonRepository.AlbumCover cover : albumWebtoonRepository.findCovers(userId)) {
            coversByAlbum.computeIfAbsent(cover.getAlbumId(), id -> new ArrayList<>())
                    .add(new CoverRef(cover.getWebtoonId(), cover.getImageUrl()));
        }

        List<AlbumResponse> responses = albums.stream()
                .map(album -> toResponse(
                        album,
                        counts.getOrDefault(album.getId(), 0L),
                        coversByAlbum.getOrDefault(album.getId(), List.of())
                ))
                .toList();

        return new AlbumListResponse(
                webtoonRepository.countByUser_Id(userId),
                webtoonRepository.countFavorites(userId),
                responses
        );
    }

    /** G-3. 앨범 만들기. 처음에 담을 만화는 모두 내 만화여야 한다. */
    @Transactional
    public AlbumResponse create(Long userId, String name, List<Long> webtoonIds) {
        List<Webtoon> webtoons = findMyWebtoons(userId, webtoonIds);

        Album album = albumRepository.save(
                Album.create(userRepository.getReferenceById(userId), name.trim())
        );
        albumWebtoonRepository.saveAll(
                webtoons.stream().map(webtoon -> AlbumWebtoon.of(album, webtoon)).toList()
        );

        List<CoverRef> covers = webtoons.stream()
                .sorted(Comparator.comparing(Webtoon::getRecordDate).reversed())
                .map(webtoon -> new CoverRef(webtoon.getId(), webtoon.getImageUrl()))
                .toList();

        return toResponse(album, webtoons.size(), covers);
    }

    /**
     * G-4. 앨범 이름·표지 수정. 보낸 항목만 바꾼다.
     * 표지는 이 앨범에 담긴 만화여야 한다. (앨범은 내 것만 찾으므로 담긴 만화는 모두 내 만화다)
     */
    @Transactional
    public AlbumResponse update(Long userId, Long albumId, String name, Long coverWebtoonId) {
        if (name == null && coverWebtoonId == null) {
            throw new CustomException(CustomErrorCode.INVALID_INPUT);
        }

        Album album = findMyAlbum(userId, albumId);

        if (coverWebtoonId != null
                && !albumWebtoonRepository.existsByAlbum_IdAndWebtoon_Id(albumId, coverWebtoonId)) {
            throw new CustomException(CustomErrorCode.WEBTOON_NOT_IN_ALBUM);
        }
        if (name != null) {
            album.rename(name.trim());
        }
        if (coverWebtoonId != null) {
            album.changeCover(coverWebtoonId);
        }

        return toResponse(album);
    }

    /** G-5. 앨범 삭제. 만화는 남기고 앨범과 연결만 지운다. */
    @Transactional
    public void delete(Long userId, Long albumId) {
        Album album = findMyAlbum(userId, albumId);

        albumWebtoonRepository.deleteByAlbumId(albumId);
        albumRepository.delete(album);
    }

    /** G-6. 앨범에 담긴 만화를 주어진 목록으로 통째로 바꾼다(추가·제거). */
    @Transactional
    public AlbumWebtoonsResponse replaceWebtoons(Long userId, Long albumId, List<Long> webtoonIds) {
        Album album = findMyAlbum(userId, albumId);
        List<Webtoon> targets = findMyWebtoons(userId, webtoonIds);

        Set<Long> targetIds = targets.stream().map(Webtoon::getId).collect(Collectors.toSet());
        Set<Long> currentIds = new HashSet<>(albumWebtoonRepository.findWebtoonIdsByAlbumId(albumId));

        Set<Long> removed = new HashSet<>(currentIds);
        removed.removeAll(targetIds);
        if (!removed.isEmpty()) {
            albumWebtoonRepository.deleteByAlbumIdAndWebtoonIds(albumId, removed);
            // 표지로 지정한 만화가 빠지면 표지를 비워 가장 최근 만화를 보여 준다
            if (removed.contains(album.getCoverWebtoonId())) {
                album.clearCover();
            }
        }

        albumWebtoonRepository.saveAll(
                targets.stream()
                        .filter(webtoon -> !currentIds.contains(webtoon.getId()))
                        .map(webtoon -> AlbumWebtoon.of(album, webtoon))
                        .toList()
        );

        return new AlbumWebtoonsResponse(targetIds.size());
    }

    private Album findMyAlbum(Long userId, Long albumId) {
        return albumRepository.findByIdAndUser_Id(albumId, userId)
                .orElseThrow(() -> new CustomException(CustomErrorCode.ALBUM_NOT_FOUND));
    }

    /** 중복을 없애고, 하나라도 내 만화가 아니면(없는 ID 포함) 404로 응답한다. */
    private List<Webtoon> findMyWebtoons(Long userId, List<Long> webtoonIds) {
        if (webtoonIds == null || webtoonIds.isEmpty()) {
            return List.of();
        }

        Set<Long> ids = webtoonIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<Webtoon> webtoons = webtoonRepository.findByIdInAndUser_Id(ids, userId);
        if (webtoons.size() != ids.size()) {
            throw new CustomException(CustomErrorCode.WEBTOON_NOT_FOUND);
        }
        return webtoons;
    }

    private AlbumResponse toResponse(Album album) {
        List<CoverRef> covers = albumWebtoonRepository.findCoversByAlbumId(album.getId()).stream()
                .map(cover -> new CoverRef(cover.getWebtoonId(), cover.getImageUrl()))
                .toList();

        return toResponse(album, albumWebtoonRepository.countByAlbum_Id(album.getId()), covers);
    }

    /**
     * 표지는 지정한 만화가 우선이고, 없으면 앨범에 직접 설정한 이미지, 그것도 없으면 가장 최근 만화다.
     * 지정한 만화가 앨범에 더는 없으면(지정 뒤에 빠진 경우) 지정하지 않은 것으로 본다.
     *
     * @param covers 앨범에 담긴 만화를 최신 날짜 순으로 나열한 것
     */
    private AlbumResponse toResponse(Album album, long count, List<CoverRef> covers) {
        CoverRef cover = covers.stream()
                .filter(ref -> ref.webtoonId().equals(album.getCoverWebtoonId()))
                .findFirst()
                .orElse(null);
        if (cover == null && album.getCoverImageUrl() != null) {
            cover = new CoverRef(null, album.getCoverImageUrl());
        }
        if (cover == null && !covers.isEmpty()) {
            cover = covers.get(0);
        }

        return new AlbumResponse(
                album.getId(),
                album.getName(),
                cover == null ? null : storageService.presignGet(cover.imageKey()),
                cover == null ? null : cover.webtoonId(),
                count
        );
    }

    /** 표지 후보. 직접 설정한 이미지는 만화가 없어 webtoonId가 null이다. */
    private record CoverRef(Long webtoonId, String imageKey) {
    }
}
