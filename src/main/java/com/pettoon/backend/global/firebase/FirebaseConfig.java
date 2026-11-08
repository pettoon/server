package com.pettoon.backend.global.firebase;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.io.FileInputStream;
import java.io.IOException;

/**
 * Firebase(FCM) 설정.
 *
 * <p>환경변수 GOOGLE_APPLICATION_CREDENTIALS(서비스 계정 JSON 파일 경로)가 있을 때만 Firebase 빈을 만든다.
 * 없으면 경고만 남기고 FCM만 꺼진 채로 앱이 시작된다. 이 값이 없는 환경(개발서버 초기 상태, 로컬)에서
 * 앱 전체가 시작하지 못하고 재시작을 반복하는 것을 막기 위해서다.
 * 값은 있는데 파일을 읽을 수 없으면 설정 오류이므로 시작을 중단한다.
 */
@Configuration
@Profile("!test")
@Conditional(FirebaseConfig.CredentialsConfigured.class)
public class FirebaseConfig {

    static final String CREDENTIALS_KEY = "GOOGLE_APPLICATION_CREDENTIALS";

    @Bean
    public FirebaseApp firebaseApp(Environment environment) throws IOException {
        String credentialsPath = environment.getProperty(CREDENTIALS_KEY);

        try (FileInputStream inputStream = new FileInputStream(credentialsPath)) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(inputStream))
                    .build();

            return FirebaseApp.initializeApp(options);
        }
    }

    @Bean
    public FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp) {
        return FirebaseMessaging.getInstance(firebaseApp);
    }

    /** 인증 파일 경로가 설정되어 있는지 확인한다. 없으면 이유를 한 번 남긴다. */
    static class CredentialsConfigured implements Condition {

        private static final Logger log = LoggerFactory.getLogger(CredentialsConfigured.class);

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String path = context.getEnvironment().getProperty(CREDENTIALS_KEY);
            boolean configured = path != null && !path.isBlank();

            if (!configured) {
                log.warn("{} 환경변수가 없어 FCM 푸시를 사용하지 않습니다. (앱은 정상 시작합니다)", CREDENTIALS_KEY);
            }
            return configured;
        }
    }
}
