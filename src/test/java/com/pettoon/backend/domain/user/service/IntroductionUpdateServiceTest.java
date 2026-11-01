
package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.user.dto.IntroductionUpdateRequest;
import com.pettoon.backend.domain.user.dto.IntroductionUpdateResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntroductionUpdateServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserProfileService userProfileService;

    @Test
    void 프로필_소개를_정상적으로_수정한다() {
        // given
        Long userId = 1L;
        User user = mock(User.class);
        IntroductionUpdateRequest request =
                new IntroductionUpdateRequest("새로운 소개입니다.");

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(user.getId()).thenReturn(userId);
        when(user.getIntroduction()).thenReturn("새로운 소개입니다.");

        // when
        IntroductionUpdateResponse response =
                userProfileService.updateIntroduction(userId, request);

        // then
        verify(user).updateIntroduction("새로운 소개입니다.");
        verify(userRepository).flush();

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.introduction()).isEqualTo("새로운 소개입니다.");
    }

    @Test
    void 빈_문자열로_소개를_삭제한다() {
        // given
        Long userId = 1L;
        User user = mock(User.class);
        IntroductionUpdateRequest request =
                new IntroductionUpdateRequest("");

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // when
        userProfileService.updateIntroduction(userId, request);

        // then
        verify(user).updateIntroduction("");
        verify(userRepository).flush();
    }

    @Test
    void 존재하지_않는_사용자는_소개를_수정할_수_없다() {
        // given
        Long userId = 99L;
        IntroductionUpdateRequest request =
                new IntroductionUpdateRequest("소개 수정");

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                userProfileService.updateIntroduction(userId, request)
        ).isInstanceOf(CustomException.class);

        verify(userRepository, never()).flush();
    }
}
