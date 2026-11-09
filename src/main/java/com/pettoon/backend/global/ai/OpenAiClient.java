package com.pettoon.backend.global.ai;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** OpenAI REST API를 JDK HttpClient로 직접 호출한다. 테스트 결과: docs/이미지_생성_파이프라인.md */
@Slf4j
@Component
public class OpenAiClient implements AnimalClassifier, ImageGenerator, TextModerator {

    private static final String CLASSIFY_RULES =
            "You screen photos for a pet-webtoon app. For each image/panel decide the category of its MAIN subject: "
                    + "'animal_photo' = a real living animal (dog, cat, hamster, rabbit, bird, etc.) appears in a photograph; "
                    + "'toy_or_drawing' = plush toy, figurine, statue, cartoon, drawing or illustration of an animal; "
                    + "'none' = no animal (people only, food, objects, empty pet bed, scenery). "
                    + "A person together with a real animal counts as animal_photo.";

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final OpenAiProperties properties;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public OpenAiClient(OpenAiProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<PhotoCategory> classify(byte[] mergedJpeg) {
        List<String> categories = List.of("animal_photo", "toy_or_drawing", "none");
        Map<String, Object> schema = Map.of(
                "type", "json_schema",
                "json_schema", Map.of(
                        "name", "r",
                        "strict", true,
                        "schema", Map.of(
                                "type", "object",
                                "additionalProperties", false,
                                "properties", Map.of("panels", Map.of(
                                        "type", "array",
                                        "items", Map.of("type", "string", "enum", categories),
                                        "minItems", 3,
                                        "maxItems", 3)),
                                "required", List.of("panels"))));
        Map<String, Object> body = Map.of(
                "model", properties.classifyModel(),
                "messages", List.of(
                        Map.of("role", "system", "content", CLASSIFY_RULES),
                        Map.of("role", "user", "content", List.of(
                                Map.of("type", "text", "text",
                                        "This image has 3 wide (2:1) panels stacked top to bottom. "
                                                + "Classify each panel in order (top, middle, bottom)."),
                                Map.of("type", "image_url", "image_url", Map.of(
                                        "url", "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(mergedJpeg),
                                        "detail", "high"))))),
                "response_format", schema,
                "max_completion_tokens", 3000);

        HttpRequest request = request("/v1/chat/completions")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();

        try {
            Map<?, ?> response = readJson(send(request, "판별"));
            String content = (String) ((Map<?, ?>) ((Map<?, ?>) ((List<?>) response.get("choices")).get(0))
                    .get("message")).get("content");
            List<?> panels = (List<?>) MAPPER.readValue(content, Map.class).get("panels");
            if (panels == null || panels.size() != 3) {
                throw new AiCallException("판별 응답의 컷 수가 3이 아닙니다.", 200, false);
            }
            return panels.stream().map(p -> PhotoCategory.fromApi(String.valueOf(p))).toList();
        } catch (AiCallException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiCallException("판별 응답을 읽을 수 없습니다.", e);
        }
    }

    /** OpenAI Moderation(/v1/moderations). 이미지 생성과 같은 키를 쓰고, 별도 요금은 없다. */
    @Override
    public ModerationResult moderate(String text) {
        Map<String, Object> body = Map.of("model", properties.moderationModel(), "input", text);
        HttpRequest request = request("/v1/moderations")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();

        try {
            Map<?, ?> response = readJson(send(request, "문장 검사"));
            Map<?, ?> result = (Map<?, ?>) ((List<?>) response.get("results")).get(0);
            boolean flagged = Boolean.TRUE.equals(result.get("flagged"));
            Map<?, ?> categories = (Map<?, ?>) result.get("categories");
            List<String> hits = categories == null ? List.of() : categories.entrySet().stream()
                    .filter(entry -> Boolean.TRUE.equals(entry.getValue()))
                    .map(entry -> String.valueOf(entry.getKey()))
                    .sorted()
                    .toList();
            return new ModerationResult(flagged, hits);
        } catch (AiCallException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiCallException("문장 검사 응답을 읽을 수 없습니다.", e);
        }
    }

    @Override
    public byte[] generate(byte[] mergedJpeg, String prompt) {
        return edit(List.of(new EditImage("in.jpg", "image/jpeg", mergedJpeg)), prompt);
    }

    @Override
    public byte[] edit(List<EditImage> images, String prompt) {
        String boundary = UUID.randomUUID().toString().replace("-", "");
        int total = images.stream().mapToInt(image -> image.content().length).sum();
        ByteArrayOutputStream out = new ByteArrayOutputStream(total + 1024);
        writeField(out, boundary, "model", properties.imageModel());
        writeField(out, boundary, "size", "1024x1536");
        writeField(out, boundary, "n", "1");
        writeField(out, boundary, "prompt", prompt);
        // 이미지가 한 장이면 image, 여러 장이면 image[]
        String fieldName = images.size() == 1 ? "image" : "image[]";
        for (EditImage image : images) {
            write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + fieldName
                    + "\"; filename=\"" + image.filename() + "\"\r\nContent-Type: " + image.mimeType() + "\r\n\r\n");
            out.writeBytes(image.content());
            write(out, "\r\n");
        }
        write(out, "--" + boundary + "--\r\n");

        HttpRequest request = request("/v1/images/edits")
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();

        try {
            Map<?, ?> response = readJson(send(request, "이미지 생성"));
            String b64 = (String) ((Map<?, ?>) ((List<?>) response.get("data")).get(0)).get("b64_json");
            return Base64.getDecoder().decode(b64);
        } catch (AiCallException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiCallException("이미지 생성 응답을 읽을 수 없습니다.", e);
        }
    }

    private HttpRequest.Builder request(String path) {
        if (!properties.hasApiKey()) {
            log.error("OPENAI_API_KEY 환경변수가 설정되지 않았습니다.");
            throw new AiCallException("OpenAI 키가 설정되지 않았습니다.", 0, false);
        }
        return HttpRequest.newBuilder(URI.create(properties.baseUrl() + path))
                .timeout(Duration.ofSeconds(properties.timeoutSeconds()))
                .header("Authorization", "Bearer " + properties.apiKey());
    }

    private String send(HttpRequest request, String what) {
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AiCallException(what + " 호출에 실패했습니다.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiCallException(what + " 호출이 중단되었습니다.", e);
        }
        if (response.statusCode() != 200) {
            String body = response.body() == null ? "" : response.body();
            boolean rejected = response.statusCode() == 400
                    && (body.contains("content_policy_violation") || body.contains("moderation_blocked"));
            log.warn("OpenAI {} 호출 실패 status={} body={}", what, response.statusCode(),
                    body.substring(0, Math.min(body.length(), 300)));
            throw new AiCallException(what + " 호출이 거부되었습니다. status=" + response.statusCode(),
                    response.statusCode(), rejected);
        }
        return response.body();
    }

    private static Map<?, ?> readJson(String json) {
        return MAPPER.readValue(json, Map.class);
    }

    private static void writeField(ByteArrayOutputStream out, String boundary, String name, String value) {
        write(out, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n"
                + value + "\r\n");
    }

    private static void write(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.UTF_8));
    }
}
