
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.follow.repository.FollowRepository;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.dto.UserSearchResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.storage.StorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserSearchServiceTest {

    @Mock
    private PetRepository petRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private UserSearchService userSearchService;

    private User user2;
    private User user4;
    private User user5;

    private Pet pet2;
    private Pet pet4;
    private Pet pet5;

    @BeforeEach
    void setUp() {
        user2 = createUser(2L, "테스트유저");
        user4 = createUser(4L, "테스트유저A");
        user5 = createUser(5L, "테스트유저B");

        pet2 = createPet(1L, user2, "코코");
        pet4 = createPet(3L, user4, "초코");
        pet5 = createPet(4L, user5, "보리");
    }

    private User createUser(Long id, String nickname) {
        User user = User.create(id + 10000L, nickname, null);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }


    private Pet createPet(Long id, User user, String name) {
        Pet pet = Pet.create(
                user,
                name,
                PetSpecies.DOG,
                "말티즈",
                PetGender.MALE,
                LocalDate.of(2024, 1, 1),
                null
        );

        ReflectionTestUtils.setField(pet, "id", id);
        return pet;
    }


    @Test
    @DisplayName("검색어가 없으면 본인을 제외한 사용자 목록을 조회한다")
    void searchUsers_withoutKeyword() {
        when(petRepository.findAllSearchPets(
                eq(1L), isNull(), any(Pageable.class)
        )).thenReturn(List.of(pet2, pet4));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, null, null, 20);

        assertThat(result.users()).hasSize(2);
        assertThat(result.users())
                .extracting("userId")
                .containsExactly(2L, 4L);

        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();

        verify(petRepository).findAllSearchPets(
                eq(1L), isNull(), any(Pageable.class)
        );
    }

    @Test
    @DisplayName("검색 결과의 프로필 사진은 축소본이 있으면 축소본 주소를 쓴다")
    void searchUsers_usesProfileThumbnail() {
        Pet withThumbnail = Pet.create(user2, "코코", PetSpecies.DOG, "말티즈", PetGender.MALE,
                LocalDate.of(2024, 1, 1), "pets/a.jpg");
        ReflectionTestUtils.setField(withThumbnail, "id", 1L);
        withThumbnail.updateProfileThumbnail("pets/a-thumb.jpg");

        Pet withoutThumbnail = Pet.create(user4, "초코", PetSpecies.DOG, "말티즈", PetGender.MALE,
                LocalDate.of(2024, 1, 1), "pets/b.jpg");
        ReflectionTestUtils.setField(withoutThumbnail, "id", 3L);

        when(petRepository.findAllSearchPets(eq(1L), isNull(), any(Pageable.class)))
                .thenReturn(List.of(withThumbnail, withoutThumbnail));
        when(followRepository.findFollowingUserIds(eq(1L), anyList())).thenReturn(List.of());
        when(storageService.presignGet("pets/a-thumb.jpg")).thenReturn("https://s/a-thumb");
        when(storageService.presignGet("pets/b.jpg")).thenReturn("https://s/b");

        UserSearchResponse result = userSearchService.searchUsers(1L, null, null, 20);

        assertThat(result.users()).extracting("profileImageUrl")
                .containsExactly("https://s/a-thumb", "https://s/b");
        verify(storageService, never()).presignGet("pets/a.jpg");
    }

    @Test
    @DisplayName("반려동물 이름으로 부분 검색한다")
    void searchUsers_byPetName() {
        when(petRepository.searchPetsByName(
                eq(1L), eq("초"), isNull(), any(Pageable.class)
        )).thenReturn(List.of(pet4));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, "초", null, 20);

        assertThat(result.users()).hasSize(1);
        assertThat(result.users().get(0).petName()).isEqualTo("초코");
        assertThat(result.users().get(0).nickname()).isEqualTo("테스트유저A");
    }

    @Test
    @DisplayName("검색어 앞뒤 공백을 제거한다")
    void searchUsers_trimKeyword() {
        when(petRepository.searchPetsByName(
                eq(1L), eq("초코"), isNull(), any(Pageable.class)
        )).thenReturn(List.of(pet4));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, "  초코  ", null, 20);

        assertThat(result.users()).hasSize(1);

        verify(petRepository).searchPetsByName(
                eq(1L), eq("초코"), isNull(), any(Pageable.class)
        );
    }

    @Test
    @DisplayName("검색 결과가 없으면 빈 목록을 반환한다")
    void searchUsers_emptyResult() {
        when(petRepository.searchPetsByName(
                eq(1L), eq("없는이름"), isNull(), any(Pageable.class)
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, "없는이름", null, 20);

        assertThat(result.users()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();

        verifyNoInteractions(followRepository);
    }

    @Test
    @DisplayName("다음 페이지가 있으면 hasNext와 nextCursor를 반환한다")
    void searchUsers_hasNext() {
        // size=1이므로 Repository에서 size+1인 2개를 조회
        when(petRepository.findAllSearchPets(
                eq(1L), isNull(), any(Pageable.class)
        )).thenReturn(List.of(pet2, pet4));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, null, null, 1);

        assertThat(result.users()).hasSize(1);
        assertThat(result.users().get(0).userId()).isEqualTo(2L);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(2L);

        verify(petRepository).findAllSearchPets(
                eq(1L),
                isNull(),
                argThat(pageable ->
                        pageable.getPageSize() == 2
                )
        );
    }

    @Test
    @DisplayName("커서를 전달하면 다음 페이지를 조회한다")
    void searchUsers_nextPage() {
        when(petRepository.findAllSearchPets(
                eq(1L), eq(2L), any(Pageable.class)
        )).thenReturn(List.of(pet4, pet5));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, null, 2L, 1);

        assertThat(result.users()).hasSize(1);
        assertThat(result.users().get(0).userId()).isEqualTo(4L);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(4L);
    }

    @Test
    @DisplayName("팔로우 중인 사용자는 isFollowing이 true이다")
    void searchUsers_followingTrue() {
        when(petRepository.searchPetsByName(
                eq(1L), eq("초코"), isNull(), any(Pageable.class)
        )).thenReturn(List.of(pet4));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of(4L));

        UserSearchResponse result =
                userSearchService.searchUsers(1L, "초코", null, 20);

        assertThat(result.users()).hasSize(1);
        assertThat(result.users().get(0).isFollowing()).isTrue();
    }

    @Test
    @DisplayName("팔로우하지 않은 사용자는 isFollowing이 false이다")
    void searchUsers_followingFalse() {
        when(petRepository.searchPetsByName(
                eq(1L), eq("초코"), isNull(), any(Pageable.class)
        )).thenReturn(List.of(pet4));

        when(followRepository.findFollowingUserIds(
                eq(1L), anyList()
        )).thenReturn(List.of());

        UserSearchResponse result =
                userSearchService.searchUsers(1L, "초코", null, 20);

        assertThat(result.users()).hasSize(1);
        assertThat(result.users().get(0).isFollowing()).isFalse();
    }

    @Test
    @DisplayName("size가 0이면 예외가 발생한다")
    void searchUsers_invalidSizeZero() {
        assertThatThrownBy(() ->
                userSearchService.searchUsers(1L, null, null, 0)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(petRepository, followRepository);
    }

    @Test
    @DisplayName("size가 101이면 예외가 발생한다")
    void searchUsers_invalidSizeOverMax() {
        assertThatThrownBy(() ->
                userSearchService.searchUsers(1L, null, null, 101)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(petRepository, followRepository);
    }

    @Test
    @DisplayName("cursor가 음수이면 예외가 발생한다")
    void searchUsers_invalidCursor() {
        assertThatThrownBy(() ->
                userSearchService.searchUsers(1L, null, -1L, 20)
        ).isInstanceOf(CustomException.class);

        verifyNoInteractions(petRepository, followRepository);
    }
}
