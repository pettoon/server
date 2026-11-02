package com.pettoon.backend.domain.album.service;

import com.pettoon.backend.domain.album.dto.AlbumListResponse;
import com.pettoon.backend.domain.album.dto.AlbumResponse;
import com.pettoon.backend.domain.album.dto.AlbumWebtoonsResponse;
import com.pettoon.backend.domain.album.entity.Album;
import com.pettoon.backend.domain.album.entity.AlbumWebtoon;
import com.pettoon.backend.domain.album.repository.AlbumRepository;
import com.pettoon.backend.domain.album.repository.AlbumWebtoonRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.repository.WebtoonRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlbumServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private AlbumRepository albumRepository;

    @Mock
    private AlbumWebtoonRepository albumWebtoonRepository;

    @Mock
    private WebtoonRepository webtoonRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private AlbumService albumService;

    @BeforeEach
    void setUp() {
        lenient().when(storageService.presignGet(anyString()))
                .thenAnswer(invocation -> "https://signed/" + invocation.getArgument(0));
    }

    @Test
    void 앨범_목록은_개수와_커버를_담고_전체_즐겨찾기_수도_돌려준다() {
        Album withCover = album(1L, "직접 고른 커버", "album/custom.png");
        Album noCover = album(2L, "집안세컷", null);
        Album empty = album(3L, "빈 앨범", null);
        // 목 객체는 when(...) 밖에서 먼저 만들어야 한다(중첩 스터빙 방지)
        List<AlbumWebtoonRepository.AlbumCount> counts = List.of(count(1L, 5), count(2L, 3));
        // 최신 날짜 순이라 앨범마다 처음 나온 이미지가 가장 최근 만화의 것이다
        List<AlbumWebtoonRepository.AlbumCover> covers = List.of(
                cover(2L, 21L, "w/latest.png"), cover(1L, 11L, "w/x.png"), cover(2L, 20L, "w/older.png"));
        when(albumRepository.findByUser_IdOrderByIdDesc(USER_ID)).thenReturn(List.of(empty, noCover, withCover));
        when(albumWebtoonRepository.countByAlbum(USER_ID)).thenReturn(counts);
        when(albumWebtoonRepository.findCovers(USER_ID)).thenReturn(covers);
        when(webtoonRepository.countByUser_Id(USER_ID)).thenReturn(24L);
        when(webtoonRepository.countFavorites(USER_ID)).thenReturn(12L);

        AlbumListResponse response = albumService.getAlbums(USER_ID);

        assertThat(response.totalCount()).isEqualTo(24L);
        assertThat(response.favoriteCount()).isEqualTo(12L);
        assertThat(response.albums()).extracting("name").containsExactly("빈 앨범", "집안세컷", "직접 고른 커버");
        assertThat(response.albums()).extracting("count").containsExactly(0L, 3L, 5L);
        assertThat(response.albums()).extracting("coverImageUrl").containsExactly(
                null, "https://signed/w/latest.png", "https://signed/album/custom.png");
        // 직접 설정한 이미지는 만화가 아니라서 표지 만화 ID가 없다
        assertThat(response.albums()).extracting("coverWebtoonId").containsExactly(null, 21L, null);
    }

    @Test
    void 앨범_목록에서_지정한_표지가_가장_최근_만화보다_우선한다() {
        Album picked = album(2L, "표지 지정", null);
        picked.changeCover(20L);
        // 지정한 만화(30)가 앨범에서 이미 빠졌다면 지정하지 않은 것으로 본다
        Album stale = album(3L, "빠진 표지", null);
        stale.changeCover(30L);
        List<AlbumWebtoonRepository.AlbumCover> covers = List.of(
                cover(2L, 21L, "w/latest.png"), cover(2L, 20L, "w/older.png"), cover(3L, 31L, "w/only.png"));
        when(albumRepository.findByUser_IdOrderByIdDesc(USER_ID)).thenReturn(List.of(stale, picked));
        when(albumWebtoonRepository.countByAlbum(USER_ID)).thenReturn(List.of());
        when(albumWebtoonRepository.findCovers(USER_ID)).thenReturn(covers);

        AlbumListResponse response = albumService.getAlbums(USER_ID);

        assertThat(response.albums()).extracting("coverWebtoonId").containsExactly(31L, 20L);
        assertThat(response.albums()).extracting("coverImageUrl")
                .containsExactly("https://signed/w/only.png", "https://signed/w/older.png");
    }

    @Test
    void 앨범을_만들면_이름을_다듬고_내_만화를_담고_가장_최근_만화를_커버로_쓴다() {
        stubSave(7L);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(BeanUtils.instantiateClass(User.class));
        Webtoon older = webtoon(1L, LocalDate.of(2026, 10, 1), "w/old.png");
        Webtoon newer = webtoon(2L, LocalDate.of(2026, 10, 20), "w/new.png");
        when(webtoonRepository.findByIdInAndUser_Id(any(Collection.class), eq(USER_ID)))
                .thenReturn(List.of(older, newer));

        // 중복 ID(2)는 한 번만 센다
        AlbumResponse response = albumService.create(USER_ID, "  새 앨범  ", List.of(1L, 2L, 2L));

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.name()).isEqualTo("새 앨범");
        assertThat(response.count()).isEqualTo(2L);
        assertThat(response.coverImageUrl()).isEqualTo("https://signed/w/new.png");
        assertThat(response.coverWebtoonId()).isEqualTo(2L);

        ArgumentCaptor<Iterable<AlbumWebtoon>> saved = ArgumentCaptor.forClass(Iterable.class);
        verify(albumWebtoonRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(2);
    }

    @Test
    void 만화를_담지_않고도_앨범을_만들_수_있다() {
        stubSave(8L);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(BeanUtils.instantiateClass(User.class));

        AlbumResponse response = albumService.create(USER_ID, "빈 앨범", null);

        assertThat(response.count()).isZero();
        assertThat(response.coverImageUrl()).isNull();
        assertThat(response.coverWebtoonId()).isNull();
        verify(webtoonRepository, never()).findByIdInAndUser_Id(any(), anyLong());
    }

    @Test
    void 내_만화가_아닌_것이_있으면_앨범을_만들지_않고_404이다() {
        // 요청한 ID는 2개인데 내 만화는 1개뿐
        when(webtoonRepository.findByIdInAndUser_Id(any(Collection.class), eq(USER_ID)))
                .thenReturn(List.of(webtoon(1L, LocalDate.of(2026, 10, 1), "w/old.png")));

        assertThatThrownBy(() -> albumService.create(USER_ID, "앨범", List.of(1L, 99L)))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_FOUND));
        verify(albumRepository, never()).save(any());
    }

    @Test
    void 앨범_이름을_바꾸면_개수와_커버와_함께_돌려준다() {
        Album album = album(5L, "이전 이름", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        List<AlbumWebtoonRepository.AlbumCover> covers = List.of(cover(5L, 8L, "w/latest.png"));
        when(albumWebtoonRepository.findCoversByAlbumId(5L)).thenReturn(covers);
        when(albumWebtoonRepository.countByAlbum_Id(5L)).thenReturn(4L);

        AlbumResponse response = albumService.update(USER_ID, 5L, " 새 이름 ", null);

        assertThat(album.getName()).isEqualTo("새 이름");
        assertThat(response.name()).isEqualTo("새 이름");
        assertThat(response.count()).isEqualTo(4L);
        assertThat(response.coverImageUrl()).isEqualTo("https://signed/w/latest.png");
        assertThat(album.getCoverWebtoonId()).isNull();
    }

    @Test
    void 앨범에_담긴_만화를_표지로_지정하면_이름은_그대로_두고_그_만화를_돌려준다() {
        Album album = album(5L, "그대로", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        when(albumWebtoonRepository.existsByAlbum_IdAndWebtoon_Id(5L, 7L)).thenReturn(true);
        List<AlbumWebtoonRepository.AlbumCover> covers =
                List.of(cover(5L, 8L, "w/latest.png"), cover(5L, 7L, "w/picked.png"));
        when(albumWebtoonRepository.findCoversByAlbumId(5L)).thenReturn(covers);
        when(albumWebtoonRepository.countByAlbum_Id(5L)).thenReturn(2L);

        AlbumResponse response = albumService.update(USER_ID, 5L, null, 7L);

        assertThat(album.getName()).isEqualTo("그대로");
        assertThat(album.getCoverWebtoonId()).isEqualTo(7L);
        assertThat(response.coverWebtoonId()).isEqualTo(7L);
        assertThat(response.coverImageUrl()).isEqualTo("https://signed/w/picked.png");
    }

    @Test
    void 앨범에_담기지_않은_만화는_표지로_지정할_수_없고_아무것도_바꾸지_않는다() {
        Album album = album(5L, "그대로", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        when(albumWebtoonRepository.existsByAlbum_IdAndWebtoon_Id(5L, 77L)).thenReturn(false);

        assertThatThrownBy(() -> albumService.update(USER_ID, 5L, "새 이름", 77L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.WEBTOON_NOT_IN_ALBUM));
        assertThat(album.getName()).isEqualTo("그대로");
        assertThat(album.getCoverWebtoonId()).isNull();
    }

    @Test
    void 이름과_표지를_모두_보내지_않으면_400이다() {
        assertThatThrownBy(() -> albumService.update(USER_ID, 5L, null, null))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_INPUT));
        verify(albumRepository, never()).findByIdAndUser_Id(anyLong(), anyLong());
    }

    @Test
    void 내_앨범이_아니면_이름_수정도_삭제도_담기_변경도_404이다() {
        when(albumRepository.findByIdAndUser_Id(99L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> albumService.update(USER_ID, 99L, "이름", null))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.ALBUM_NOT_FOUND));
        assertThatThrownBy(() -> albumService.delete(USER_ID, 99L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.ALBUM_NOT_FOUND));
        assertThatThrownBy(() -> albumService.replaceWebtoons(USER_ID, 99L, List.of()))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.ALBUM_NOT_FOUND));
        verify(albumRepository, never()).delete(any());
    }

    @Test
    void 앨범을_지우면_연결을_먼저_지우고_앨범을_지운다() {
        Album album = album(5L, "삭제할 앨범", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));

        albumService.delete(USER_ID, 5L);

        InOrder order = inOrder(albumWebtoonRepository, albumRepository);
        order.verify(albumWebtoonRepository).deleteByAlbumId(5L);
        order.verify(albumRepository).delete(album);
    }

    @Test
    void 담긴_만화를_바꾸면_빠진_것은_지우고_새로_생긴_것만_담는다() {
        Album album = album(5L, "앨범", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        // 지금 앨범에는 1, 2가 있고 3으로 바꾸려 한다: 목표는 2, 3
        when(webtoonRepository.findByIdInAndUser_Id(any(Collection.class), eq(USER_ID))).thenReturn(List.of(
                webtoon(2L, LocalDate.of(2026, 10, 2), "w/2.png"),
                webtoon(3L, LocalDate.of(2026, 10, 3), "w/3.png")));
        when(albumWebtoonRepository.findWebtoonIdsByAlbumId(5L)).thenReturn(List.of(1L, 2L));

        AlbumWebtoonsResponse response = albumService.replaceWebtoons(USER_ID, 5L, List.of(2L, 3L));

        assertThat(response.count()).isEqualTo(2L);
        verify(albumWebtoonRepository).deleteByAlbumIdAndWebtoonIds(5L, Set.of(1L));

        ArgumentCaptor<Iterable<AlbumWebtoon>> saved = ArgumentCaptor.forClass(Iterable.class);
        verify(albumWebtoonRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(1);
    }

    @Test
    void 표지로_지정한_만화가_앨범에서_빠지면_표지를_비운다() {
        Album album = album(5L, "앨범", null);
        album.changeCover(1L);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        when(webtoonRepository.findByIdInAndUser_Id(any(Collection.class), eq(USER_ID)))
                .thenReturn(List.of(webtoon(2L, LocalDate.of(2026, 10, 2), "w/2.png")));
        when(albumWebtoonRepository.findWebtoonIdsByAlbumId(5L)).thenReturn(List.of(1L, 2L));

        albumService.replaceWebtoons(USER_ID, 5L, List.of(2L));

        assertThat(album.getCoverWebtoonId()).isNull();
    }

    @Test
    void 표지가_아닌_만화가_빠지면_표지는_그대로이다() {
        Album album = album(5L, "앨범", null);
        album.changeCover(2L);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        when(webtoonRepository.findByIdInAndUser_Id(any(Collection.class), eq(USER_ID)))
                .thenReturn(List.of(webtoon(2L, LocalDate.of(2026, 10, 2), "w/2.png")));
        when(albumWebtoonRepository.findWebtoonIdsByAlbumId(5L)).thenReturn(List.of(1L, 2L));

        albumService.replaceWebtoons(USER_ID, 5L, List.of(2L));

        assertThat(album.getCoverWebtoonId()).isEqualTo(2L);
    }

    @Test
    void 빈_목록으로_바꾸면_모두_빠지고_아무것도_담지_않는다() {
        Album album = album(5L, "앨범", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        when(albumWebtoonRepository.findWebtoonIdsByAlbumId(5L)).thenReturn(List.of(1L, 2L));

        AlbumWebtoonsResponse response = albumService.replaceWebtoons(USER_ID, 5L, List.of());

        assertThat(response.count()).isZero();
        verify(albumWebtoonRepository).deleteByAlbumIdAndWebtoonIds(5L, Set.of(1L, 2L));
    }

    @Test
    void 바뀐_것이_없으면_지우지_않는다() {
        Album album = album(5L, "앨범", null);
        when(albumRepository.findByIdAndUser_Id(5L, USER_ID)).thenReturn(Optional.of(album));
        when(webtoonRepository.findByIdInAndUser_Id(any(Collection.class), eq(USER_ID)))
                .thenReturn(List.of(webtoon(1L, LocalDate.of(2026, 10, 1), "w/1.png")));
        when(albumWebtoonRepository.findWebtoonIdsByAlbumId(5L)).thenReturn(List.of(1L));

        albumService.replaceWebtoons(USER_ID, 5L, List.of(1L));

        verify(albumWebtoonRepository, never()).deleteByAlbumIdAndWebtoonIds(anyLong(), any());
    }

    private void stubSave(Long id) {
        when(albumRepository.save(any(Album.class))).thenAnswer(invocation -> {
            Album saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", id);
            return saved;
        });
    }

    private Album album(Long id, String name, String coverImageUrl) {
        Album album = BeanUtils.instantiateClass(Album.class);
        ReflectionTestUtils.setField(album, "id", id);
        ReflectionTestUtils.setField(album, "name", name);
        ReflectionTestUtils.setField(album, "coverImageUrl", coverImageUrl);
        return album;
    }

    private Webtoon webtoon(Long id, LocalDate recordDate, String imageUrl) {
        Webtoon webtoon = BeanUtils.instantiateClass(Webtoon.class);
        ReflectionTestUtils.setField(webtoon, "id", id);
        ReflectionTestUtils.setField(webtoon, "recordDate", recordDate);
        ReflectionTestUtils.setField(webtoon, "imageUrl", imageUrl);
        return webtoon;
    }

    private AlbumWebtoonRepository.AlbumCount count(Long albumId, long count) {
        AlbumWebtoonRepository.AlbumCount row = mock(AlbumWebtoonRepository.AlbumCount.class);
        when(row.getAlbumId()).thenReturn(albumId);
        when(row.getWebtoonCount()).thenReturn(count);
        return row;
    }

    private AlbumWebtoonRepository.AlbumCover cover(Long albumId, Long webtoonId, String imageUrl) {
        AlbumWebtoonRepository.AlbumCover row = mock(AlbumWebtoonRepository.AlbumCover.class);
        lenient().when(row.getAlbumId()).thenReturn(albumId);
        lenient().when(row.getWebtoonId()).thenReturn(webtoonId);
        lenient().when(row.getImageUrl()).thenReturn(imageUrl);
        return row;
    }
}
