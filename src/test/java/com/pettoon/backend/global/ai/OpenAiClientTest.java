package com.pettoon.backend.global.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 가짜 OpenAI 서버(JDK HttpServer)로 요청 모양과 응답 해석을 확인한다. 실제 API는 호출하지 않는다. */
class OpenAiClientTest {

    private HttpServer server;
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();

    private int status = 200;
    private String responseBody = "{}";

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private OpenAiClient client(String apiKey) {
        return new OpenAiClient(new OpenAiProperties(
                apiKey, "http://localhost:" + server.getAddress().getPort(), "image-model-x", "classify-model-x", 5, "moderation-model-x"));
    }

    @Test
    void 판별_결과를_컷_순서대로_읽는다() {
        responseBody = "{\"choices\":[{\"message\":{\"content\":"
                + "\"{\\\"panels\\\":[\\\"animal_photo\\\",\\\"none\\\",\\\"toy_or_drawing\\\"]}\"}}]}";

        List<PhotoCategory> result = client("test-key").classify(new byte[] {1, 2, 3});

        assertThat(result).containsExactly(
                PhotoCategory.ANIMAL_PHOTO, PhotoCategory.NONE, PhotoCategory.TOY_OR_DRAWING);
        assertThat(authorization.get()).isEqualTo("Bearer test-key");
        assertThat(contentType.get()).isEqualTo("application/json");
        assertThat(body.get()).contains("classify-model-x", "data:image/jpeg;base64,");
    }

    @Test
    void 모르는_판별_값은_동물_아님으로_본다() {
        responseBody = "{\"choices\":[{\"message\":{\"content\":"
                + "\"{\\\"panels\\\":[\\\"animal_photo\\\",\\\"cat\\\",\\\"animal_photo\\\"]}\"}}]}";

        assertThat(client("test-key").classify(new byte[] {1}))
                .containsExactly(PhotoCategory.ANIMAL_PHOTO, PhotoCategory.NONE, PhotoCategory.ANIMAL_PHOTO);
    }

    @Test
    void 판별_응답의_컷_수가_3이_아니면_실패이다() {
        responseBody = "{\"choices\":[{\"message\":{\"content\":\"{\\\"panels\\\":[\\\"animal_photo\\\"]}\"}}]}";

        assertThatThrownBy(() -> client("test-key").classify(new byte[] {1}))
                .isInstanceOf(AiCallException.class);
    }

    @Test
    void 이미지_생성은_모델_크기_프롬프트와_사진을_multipart로_보내고_PNG를_돌려준다() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
        responseBody = "{\"data\":[{\"b64_json\":\"" + Base64.getEncoder().encodeToString(png) + "\"}]}";

        byte[] result = client("test-key").generate(new byte[] {10, 20, 30}, "draw three panels");

        assertThat(result).isEqualTo(png);
        assertThat(contentType.get()).startsWith("multipart/form-data; boundary=");
        assertThat(authorization.get()).isEqualTo("Bearer test-key");
        assertThat(body.get())
                .contains("name=\"model\"", "image-model-x")
                .contains("name=\"size\"", "1024x1536")
                .contains("name=\"n\"")
                .contains("name=\"prompt\"", "draw three panels")
                .contains("name=\"image\"; filename=\"in.jpg\"", "Content-Type: image/jpeg");
    }

    @Test
    void 이미지를_여러_장_보내면_image_배열_필드로_모두_보낸다() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 9};
        responseBody = "{\"data\":[{\"b64_json\":\"" + Base64.getEncoder().encodeToString(png) + "\"}]}";

        byte[] result = client("test-key").edit(List.of(
                new ImageGenerator.EditImage("webtoon.png", "image/png", new byte[] {1, 2, 3}),
                new ImageGenerator.EditImage("photo.jpg", "image/jpeg", new byte[] {4, 5, 6})), "redraw the middle panel");

        assertThat(result).isEqualTo(png);
        String sent = body.get();
        assertThat(sent)
                .contains("name=\"image[]\"; filename=\"webtoon.png\"", "Content-Type: image/png")
                .contains("name=\"image[]\"; filename=\"photo.jpg\"", "Content-Type: image/jpeg")
                .contains("redraw the middle panel")
                .doesNotContain("name=\"image\";");
        assertThat(sent.indexOf("webtoon.png")).as("첫 이미지가 고칠 대상").isLessThan(sent.indexOf("photo.jpg"));
    }

    @Test
    void 안전_정책으로_거부되면_거부_표시가_붙는다() {
        status = 400;
        responseBody = "{\"error\":{\"code\":\"content_policy_violation\",\"message\":\"blocked\"}}";

        assertThatThrownBy(() -> client("test-key").generate(new byte[] {1}, "p"))
                .isInstanceOfSatisfying(AiCallException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(400);
                    assertThat(e.isContentRejected()).isTrue();
                });
    }

    @Test
    void 서버_오류는_거부가_아닌_일반_실패이다() {
        status = 500;
        responseBody = "{\"error\":{\"message\":\"boom\"}}";

        assertThatThrownBy(() -> client("test-key").generate(new byte[] {1}, "p"))
                .isInstanceOfSatisfying(AiCallException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(500);
                    assertThat(e.isContentRejected()).isFalse();
                });
        assertThat(requests.get()).as("비용이 나가는 호출은 재시도하지 않는다").isEqualTo(1);
    }

    @Test
    void 키가_없으면_요청을_보내지_않고_실패한다() {
        assertThatThrownBy(() -> client("").generate(new byte[] {1}, "p")).isInstanceOf(AiCallException.class);
        assertThatThrownBy(() -> client(null).classify(new byte[] {1})).isInstanceOf(AiCallException.class);

        assertThat(requests.get()).isZero();
    }

    @Test
    void 문장_검사는_모델과_글을_보내고_걸린_항목만_돌려준다() {
        responseBody = "{\"results\":[{\"flagged\":true,\"categories\":"
                + "{\"violence\":true,\"sexual\":false,\"harassment\":true}}]}";

        TextModerator.ModerationResult result = client("test-key").moderate("나쁜 장면");

        assertThat(result.flagged()).isTrue();
        assertThat(result.categories()).containsExactly("harassment", "violence");
        assertThat(authorization.get()).isEqualTo("Bearer test-key");
        assertThat(contentType.get()).isEqualTo("application/json");
        assertThat(new String(body.get().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8))
                .contains("moderation-model-x", "나쁜 장면");
    }

    @Test
    void 문장_검사에_걸리지_않으면_빈_항목이다() {
        responseBody = "{\"results\":[{\"flagged\":false,\"categories\":{\"violence\":false}}]}";

        TextModerator.ModerationResult result = client("test-key").moderate("산책해요");

        assertThat(result.flagged()).isFalse();
        assertThat(result.categories()).isEmpty();
    }

    @Test
    void 문장_검사_응답을_읽을_수_없으면_실패이다() {
        responseBody = "{\"unexpected\":true}";

        assertThatThrownBy(() -> client("test-key").moderate("산책해요")).isInstanceOf(AiCallException.class);
    }

    @Test
    void 설정을_문자열로_찍어도_키는_가려진다() {
        OpenAiProperties properties = new OpenAiProperties("sk-secret-value", "http://x", "a", "b", 5, "m");

        assertThat(properties.toString()).doesNotContain("sk-secret-value").contains("****");
        assertThat(new OpenAiProperties("", "http://x", "a", "b", 5, "m").toString()).contains("(none)");
    }
}
