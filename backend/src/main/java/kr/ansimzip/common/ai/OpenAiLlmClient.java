package kr.ansimzip.common.ai;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.privacy.Masker;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 본문·키·기관 예외를 보존하지 않는 단일 Responses 요청. 모델 선택은 서버 설정으로만 받는다. */
public class OpenAiLlmClient implements LlmClient {
    private final String key, model;
    private final URI endpoint;
    private final Duration timeout;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder().build();

    public OpenAiLlmClient(String key, String model) {
        this(key, model, URI.create("https://api.openai.com/v1/responses"), Duration.ofSeconds(20));
    }

    OpenAiLlmClient(String key, String model, URI endpoint, Duration timeout) {
        this.key = key;
        this.model = model;
        this.endpoint = endpoint;
        this.timeout = timeout;
        http =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    @Override
    public String complete(LlmPrompt prompt) {
        return request(prompt, null);
    }

    @Override
    public <T> T completeJson(LlmPrompt prompt, Class<T> type) {
        try {
            JsonNode node = json.readTree(request(prompt, schema(type, 0)));
            validate(type, node);
            return json.treeToValue(node, type);
        } catch (ApiException e) {
            throw e;
        } catch (RuntimeException e) {
            throw failed();
        }
    }

    private String request(LlmPrompt prompt, Map<String, Object> schema) {
        if (key.isBlank() || model.isBlank() || prompt.maxTokens() < 1 || prompt.maxTokens() > 8192)
            throw failed();
        long start = System.nanoTime();
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("store", false);
            body.put("background", false);
            body.put("max_output_tokens", prompt.maxTokens());
            body.put(
                    "input",
                    List.of(
                            Map.of("role", "system", "content", prompt.system()),
                            Map.of("role", "user", "content", Masker.mask(prompt.user()))));
            if (schema != null)
                body.put(
                        "text",
                        Map.of(
                                "format",
                                Map.of(
                                        "type",
                                        "json_schema",
                                        "name",
                                        "structured_result",
                                        "strict",
                                        true,
                                        "schema",
                                        schema)));
            var response =
                    http.send(
                            HttpRequest.newBuilder(endpoint)
                                    .timeout(timeout)
                                    .header("Authorization", "Bearer " + key)
                                    .header("Content-Type", "application/json")
                                    .POST(
                                            HttpRequest.BodyPublishers.ofString(
                                                    json.writeValueAsString(body),
                                                    StandardCharsets.UTF_8))
                                    .build(),
                            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (System.nanoTime() - start > timeout.toNanos()) throw timedOut();
            if (response.statusCode() != 200 || response.body().length() > 1_000_000)
                throw failed();
            JsonNode root = json.readTree(response.body());
            if (!"completed".equals(root.path("status").asString())
                    || !root.path("error").isMissingNode() && !root.path("error").isNull()
                    || !root.path("output").isArray()) throw failed();
            String result = null;
            for (JsonNode item : root.path("output")) {
                if ("reasoning".equals(item.path("type").asString())) continue;
                if (!"message".equals(item.path("type").asString())
                        || !"completed".equals(item.path("status").asString())
                        || !"assistant".equals(item.path("role").asString())
                        || !item.path("content").isArray()) throw failed();
                for (JsonNode part : item.path("content")) {
                    if (!"output_text".equals(part.path("type").asString())
                            || !part.path("text").isString()
                            || result != null) throw failed();
                    result = part.path("text").asString();
                }
            }
            if (result == null || result.isBlank()) throw failed();
            return result;
        } catch (HttpTimeoutException e) {
            throw timedOut();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            // 공급자 예외에는 요청 본문·인증 헤더가 포함될 수 있다.
            throw failed();
        }
    }

    private static Map<String, Object> schema(Type type, int depth) {
        if (depth > 8) throw failed();
        if (type instanceof ParameterizedType p && p.getRawType() == List.class)
            return Map.of(
                    "type", "array", "items", schema(p.getActualTypeArguments()[0], depth + 1));
        if (type == String.class) return Map.of("type", List.of("string", "null"));
        if (type == boolean.class) return Map.of("type", "boolean");
        if (!(type instanceof Class<?> c) || !c.isRecord()) throw failed();
        Map<String, Object> properties = new LinkedHashMap<>();
        for (var part : c.getRecordComponents()) {
            Map<String, Object> property =
                    new LinkedHashMap<>(schema(part.getGenericType(), depth + 1));
            var accessor = part.getAccessor();
            if (part.getType() == String.class && accessor.isAnnotationPresent(NotNull.class))
                property.put("type", "string");
            Pattern pattern = accessor.getAnnotation(Pattern.class);
            if (pattern != null) property.put("pattern", pattern.regexp());
            Size size = accessor.getAnnotation(Size.class);
            if (size != null && part.getType() == List.class) {
                property.put("minItems", size.min());
                property.put("maxItems", size.max());
            }
            properties.put(part.getName(), property);
        }
        return Map.of(
                "type",
                "object",
                "properties",
                properties,
                "required",
                new ArrayList<>(properties.keySet()),
                "additionalProperties",
                false);
    }

    private static void validate(Type type, JsonNode value) {
        if (type instanceof ParameterizedType p && p.getRawType() == List.class) {
            if (!value.isArray() || value.size() > 1000) throw failed();
            for (JsonNode item : value) validate(p.getActualTypeArguments()[0], item);
        } else if (type == String.class) {
            if (!value.isNull() && !value.isString()) throw failed();
        } else if (type == boolean.class) {
            if (!value.isBoolean()) throw failed();
        } else if (type instanceof Class<?> c && c.isRecord()) {
            if (!value.isObject() || value.size() != c.getRecordComponents().length) throw failed();
            for (var part : c.getRecordComponents()) {
                if (!value.has(part.getName())) throw failed();
                JsonNode child = value.path(part.getName());
                var accessor = part.getAccessor();
                if (child.isNull() && accessor.isAnnotationPresent(NotNull.class)) throw failed();
                validate(part.getGenericType(), child);
                Pattern pattern = accessor.getAnnotation(Pattern.class);
                if (pattern != null
                        && !child.isNull()
                        && (!child.isString() || !child.asString().matches(pattern.regexp())))
                    throw failed();
                Size size = accessor.getAnnotation(Size.class);
                if (size != null
                        && child.isArray()
                        && (child.size() < size.min() || child.size() > size.max())) throw failed();
            }
        } else throw failed();
    }

    private static ApiException failed() {
        return new ApiException(ErrorCode.LLM_FAILED, "AI 응답을 확인하지 못했어요");
    }

    private static ApiException timedOut() {
        return new ApiException(ErrorCode.EXTERNAL_API_TIMEOUT);
    }
}
