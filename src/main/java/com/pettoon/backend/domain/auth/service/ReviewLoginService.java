package com.pettoon.backend.domain.auth.service;

import com.pettoon.backend.domain.auth.dto.ReviewLoginRequest;
import com.pettoon.backend.domain.auth.dto.TokenResponse;
import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.pet.entity.PetGender;
import com.pettoon.backend.domain.pet.entity.PetSpecies;
import com.pettoon.backend.domain.pet.repository.PetRepository;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.user.repository.UserRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import com.pettoon.backend.global.jwt.JwtTokenProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;

/**
 * 스토어 검수용 로그인. 카카오 계정이 없는 검수자가 환경변수에 정한 아이디·비밀번호로 들어오면
 * 검수 전용 사용자(약관 동의 완료, 반려동물 1마리)로 일반 로그인과 같은 JWT를 발급한다.
 *
 * <ul>
 *   <li>설정이 없으면 기능이 꺼져 있고, 틀린 자격과 똑같은 401을 돌려준다(꺼져 있다는 사실을 알리지 않는다).</li>
 *   <li>틀린 시도가 10분에 10번을 넘으면 429를 돌려준다. 서버 전체 기준이고 서버 메모리 값이다(서버를 늘리면 서버마다 센다).
 *       공격 중에는 맞는 자격도 막힐 수 있지만, 10분이 지나면 풀린다.</li>
 *   <li>검수 사용자는 처음 로그인할 때 만든다. 카카오 ID에 겹치지 않는 예약 값(-1)을 쓴다.</li>
 * </ul>
 */
@Slf4j
@Service
public class ReviewLoginService {

    /** 실제 카카오 ID는 양수라서 겹치지 않는 예약 값 */
    static final long REVIEW_KAKAO_ID = -1L;
    static final int MAX_FAILURES = 10;
    static final Duration FAILURE_WINDOW = Duration.ofMinutes(10);

    private final ReviewLoginProperties properties;
    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final Clock clock;
    private final long refreshTokenExpiration;

    private final Deque<Instant> failures = new ArrayDeque<>();

    public ReviewLoginService(ReviewLoginProperties properties,
                              UserRepository userRepository,
                              PetRepository petRepository,
                              JwtTokenProvider jwtTokenProvider,
                              Clock clock,
                              @Value("${jwt.refresh-token-expiration}") long refreshTokenExpiration) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.petRepository = petRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.clock = clock;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    @Transactional
    public TokenResponse login(ReviewLoginRequest request) {
        if (!properties.enabled()) {
            throw new CustomException(CustomErrorCode.INVALID_REVIEW_LOGIN);
        }
        requireNotBlocked();

        // 아이디가 틀려도 비밀번호까지 비교해서 어느 쪽이 틀렸는지 시간으로 알 수 없게 한다
        boolean idMatches = sameValue(request.loginId(), properties.loginId());
        boolean passwordMatches = sameValue(request.password(), properties.password());
        if (!(idMatches & passwordMatches)) {
            recordFailure();
            throw new CustomException(CustomErrorCode.INVALID_REVIEW_LOGIN);
        }

        User user = userRepository.findByKakaoId(REVIEW_KAKAO_ID)
                .orElseGet(() -> userRepository.save(User.create(REVIEW_KAKAO_ID, "Review User", null)));
        if (!petRepository.existsByUserId(user.getId())) {
            petRepository.save(Pet.create(user, "Review Pet", PetSpecies.DOG, null, PetGender.MALE, null, null));
        }

        String accessToken = jwtTokenProvider.createAccessToken(user.getId());
        String refreshToken = jwtTokenProvider.createRefreshToken(user.getId());
        user.updateRefreshToken(
                hash(refreshToken),
                LocalDateTime.now().plusNanos(refreshTokenExpiration * 1_000_000));

        log.warn("[REVIEW_LOGIN] 검수 계정으로 로그인했습니다. userId={}", user.getId());
        return new TokenResponse(accessToken, refreshToken);
    }

    private void requireNotBlocked() {
        synchronized (failures) {
            prune();
            if (failures.size() >= MAX_FAILURES) {
                throw new CustomException(CustomErrorCode.RATE_LIMITED);
            }
        }
    }

    private void recordFailure() {
        synchronized (failures) {
            prune();
            failures.addLast(clock.instant());
            log.warn("[REVIEW_LOGIN] 검수 계정 로그인에 실패했습니다. 최근 {}분 실패 {}회",
                    FAILURE_WINDOW.toMinutes(), failures.size());
        }
    }

    private void prune() {
        Instant limit = clock.instant().minus(FAILURE_WINDOW);
        while (!failures.isEmpty() && failures.peekFirst().isBefore(limit)) {
            failures.pollFirst();
        }
    }

    /** 길이와 상관없이 같은 시간이 걸리도록 해시한 값끼리 비교한다 */
    private static boolean sameValue(String given, String expected) {
        return MessageDigest.isEqual(digest(given), digest(expected));
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new CustomException(CustomErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    private static String hash(String token) {
        return HexFormat.of().formatHex(digest(token));
    }
}
