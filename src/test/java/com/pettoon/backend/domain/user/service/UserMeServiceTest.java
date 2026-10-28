package com.pettoon.backend.domain.user.service;

import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.dto.UserMeResponse;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserMeServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PetRepository petRepository;

    @InjectMocks
    private UserMeService service;

    private User user() {
        User user = User.create(900000001L, "코코 보호자", "a@b.c");   // 가입하면 세 가지 동의가 모두 채워진다
        ReflectionTestUtils.setField(user, "id", 2L);
        return user;
    }

    @Test
    void 약관에_동의하고_반려동물이_있으면_둘_다_true이다() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user()));
        when(petRepository.existsByUserId(2L)).thenReturn(true);

        UserMeResponse response = service.getMe(2L);

        assertThat(response.id()).isEqualTo(2L);
        assertThat(response.nickname()).isEqualTo("코코 보호자");
        assertThat(response.termsAgreed()).isTrue();
        assertThat(response.hasPet()).isTrue();
    }

    @Test
    void 반려동물이_없으면_hasPet이_false이다() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user()));
        when(petRepository.existsByUserId(2L)).thenReturn(false);

        assertThat(service.getMe(2L).hasPet()).isFalse();
    }

    @Test
    void 동의_세_가지_중_하나라도_비어_있으면_termsAgreed가_false이다() {
        for (String field : new String[] {"termsAgreedAt", "privacyAgreedAt", "ageAgreedAt"}) {
            User user = user();
            ReflectionTestUtils.setField(user, field, null);
            when(userRepository.findById(2L)).thenReturn(Optional.of(user));
            when(petRepository.existsByUserId(2L)).thenReturn(true);

            assertThat(service.getMe(2L).termsAgreed()).as(field + " 없음").isFalse();
        }
        // 시드처럼 동의 시각이 하나도 없는 사용자
        User none = user();
        for (String field : new String[] {"termsAgreedAt", "privacyAgreedAt", "ageAgreedAt"}) {
            ReflectionTestUtils.setField(none, field, null);
        }
        when(userRepository.findById(2L)).thenReturn(Optional.of(none));
        assertThat(service.getMe(2L).termsAgreed()).isFalse();
    }

    @Test
    void 사용자가_없으면_인증_오류이다() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMe(9L))
                .isInstanceOfSatisfying(CustomException.class, e ->
                        assertThat(e.getCustomErrorCode()).isEqualTo(CustomErrorCode.INVALID_ACCESS_TOKEN));
    }
}
