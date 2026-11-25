
package com.pettoon.backend.global.firebase;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.pettoon.backend.domain.notification.entity.NotificationType;
import com.pettoon.backend.domain.notification.repository.FcmTokenRepository;
import com.pettoon.backend.domain.notification.service.FcmPushService;
import com.pettoon.backend.domain.notification.service.FcmTokenCleanupService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class FirebaseConfigTest {

    /**
     * 테스트 프로파일(test)에서는 FirebaseConfig가 빠지므로,
     * 서버와 같은 일반 프로파일로 띄운다.
     */
    private final ApplicationContextRunner runner =
            new ApplicationContextRunner()
                    .withInitializer(context ->
                            context.getEnvironment().setActiveProfiles("dev"))
                    .withUserConfiguration(
                            FirebaseConfig.class,
                            FcmPushService.class
                    )
                    .withBean(
                            FcmTokenRepository.class,
                            () -> mock(FcmTokenRepository.class)
                    )
                    .withBean(
                            FcmTokenCleanupService.class,
                            () -> mock(FcmTokenCleanupService.class)
                    );

    @AfterEach
    void deleteFirebaseApps() {
        FirebaseApp.getApps().forEach(FirebaseApp::delete);
    }

    @Test
    void 인증_파일_경로가_없어도_앱은_시작하고_FCM만_꺼진다() {

        runner.withPropertyValues(
                "GOOGLE_APPLICATION_CREDENTIALS="
        ).run(context -> {

            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(FirebaseApp.class);
            assertThat(context).doesNotHaveBean(FirebaseMessaging.class);
            assertThat(context).hasSingleBean(FcmPushService.class);
        });
    }

    @Test
    void 푸시_서비스는_FCM이_꺼져_있으면_토큰을_조회하지_않고_조용히_끝난다() {

        runner.withPropertyValues(
                "GOOGLE_APPLICATION_CREDENTIALS="
        ).run(context -> {

            FcmPushService service =
                    context.getBean(FcmPushService.class);

            service.sendPush(
                    1L,
                    "제목",
                    "내용",
                    NotificationType.FOLLOW,
                    null,
                    3L
            );

            verifyNoInteractions(
                    context.getBean(FcmTokenRepository.class)
            );
        });
    }

    @Test
    void 경로는_있는데_파일이_없으면_설정_오류로_시작을_중단한다() {

        runner.withPropertyValues(
                "GOOGLE_APPLICATION_CREDENTIALS=/no/such/firebase.json"
        ).run(context ->
                assertThat(context).hasFailed()
        );
    }

    @Test
    void 인증_파일이_있으면_Firebase_빈을_만든다(@TempDir Path tempDir)
            throws Exception {

        Path credentials = writeFakeServiceAccount(tempDir);

        runner.withPropertyValues(
                "GOOGLE_APPLICATION_CREDENTIALS=" + credentials
        ).run(context -> {

            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(FirebaseApp.class);
            assertThat(context).hasSingleBean(FirebaseMessaging.class);
        });
    }

    /**
     * 형식만 맞는 가짜 서비스 계정 파일.
     * 초기화 때는 네트워크에 접속하지 않는다.
     */
    private Path writeFakeServiceAccount(Path dir) throws Exception {

        KeyPairGenerator generator =
                KeyPairGenerator.getInstance("RSA");

        generator.initialize(2048);

        KeyPair keyPair = generator.generateKeyPair();

        String body = Base64.getMimeEncoder(
                64,
                "\n".getBytes(StandardCharsets.UTF_8)
        ).encodeToString(keyPair.getPrivate().getEncoded());

        String pem =
                "-----BEGIN PRIVATE KEY-----\n"
                        + body
                        + "\n-----END PRIVATE KEY-----\n";

        String json = "{"
                + "\"type\":\"service_account\","
                + "\"project_id\":\"pettoon-test\","
                + "\"private_key_id\":\"test-key-id\","
                + "\"private_key\":\""
                + pem.replace("\n", "\\n")
                + "\","
                + "\"client_email\":\"test@pettoon-test.iam.gserviceaccount.com\","
                + "\"client_id\":\"1234567890\","
                + "\"token_uri\":\"https://oauth2.googleapis.com/token\""
                + "}";

        Path file = dir.resolve("firebase-test.json");

        Files.writeString(
                file,
                json,
                StandardCharsets.UTF_8
        );

        return file;
    }
}
