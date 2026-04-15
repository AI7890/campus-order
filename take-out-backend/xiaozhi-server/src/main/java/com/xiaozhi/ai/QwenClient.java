package com.xiaozhi.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaozhi.exception.BaseException;
import java.time.Duration;
import java.util.*;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class QwenClient {

    private final AiProperties properties;
    private final RestTemplateBuilder builder;
    private final ObjectMapper json = new ObjectMapper();

    public QwenClient(AiProperties properties, RestTemplateBuilder builder) {
        this.properties = properties;
        this.builder = builder;
    }

    /** Executes only explicitly registered read-only tools, with bounded model/tool rounds. */
    public JsonNode complete(
        List<Map<String, String>> input,
        List<Map<String, Object>> tools,
        java.util.function.BiFunction<String, JsonNode, Object> executor
    ) {
        if (properties.getBaseUrl() == null || properties.getBaseUrl().trim().isEmpty() || properties.getApiKey() == null || properties.getApiKey().trim().isEmpty()) {
            throw new BaseException("AI 助手尚未启用，请先在后端配置 DASHSCOPE_API_KEY");
        }
        List<Map<String, Object>> messages = new ArrayList<>();
        for (Map<String, String> message : input) messages.add(new LinkedHashMap<>(message));
        long deadline = System.nanoTime() + Duration.ofSeconds(45).toNanos();
        int calls = 0;
        Set<String> callIds = new HashSet<>();
        try {
            for (int round = 0; round < 4; round++) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("model", properties.getModel());
                body.put("messages", messages);
                body.put("enable_thinking", false);
                body.put("temperature", 0.3);
                body.put("max_tokens", 1200);
                body.put("tools", tools);
                body.put("tool_choice", round == 3 ? "none" : "auto");
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.setBearerAuth(properties.getApiKey());
                long remaining = (deadline - System.nanoTime()) / 1_000_000;
                if (remaining <= 5000) throw new IllegalStateException("AI deadline exceeded");
                RestTemplate http = builder
                    .setConnectTimeout(Duration.ofSeconds(5))
                    .setReadTimeout(Duration.ofMillis(remaining - 5000))
                    .build();
                String response = http.postForObject(
                    properties.getBaseUrl().replaceAll("/+$", "") + "/chat/completions",
                    new HttpEntity<>(body, headers),
                    String.class
                );
                JsonNode choice = json.readTree(response).path("choices").path(0);
                JsonNode message = choice.path("message");
                JsonNode requested = message.path("tool_calls");
                if (requested.isArray() && !requested.isEmpty()) {
                    if (
                        round == 3 ||
                        !"tool_calls".equals(choice.path("finish_reason").asText()) ||
                        calls + requested.size() > 6
                    ) throw new IllegalStateException("Tool limit");
                    messages.add(json.convertValue(message, Map.class));
                    for (JsonNode call : requested) {
                        String id = call.path("id").asText();
                        String name = call.path("function").path("name").asText();
                        String arguments = call.path("function").path("arguments").asText();
                        if (
                            id.isEmpty() ||
                            !callIds.add(id) ||
                            !"function".equals(call.path("type").asText()) ||
                            arguments.length() > 2000
                        ) throw new IllegalStateException("Invalid tool call");
                        boolean registered = tools
                            .stream()
                            .anyMatch(t ->
                                name.equals(((Map<?, ?>) t.get("function")).get("name"))
                            );
                        if (!registered) throw new IllegalStateException("Unknown tool");
                        JsonNode args = json.readTree(arguments);
                        if (args == null || !args.isObject()) throw new IllegalStateException(
                            "Invalid arguments"
                        );
                        Object output = executor.apply(name, args);
                        Map<String, Object> result = new LinkedHashMap<>();
                        result.put("role", "tool");
                        result.put("tool_call_id", id);
                        result.put("content", json.writeValueAsString(output));
                        messages.add(result);
                        calls++;
                    }
                } else {
                    if (
                        !"stop".equals(choice.path("finish_reason").asText())
                    ) throw new IllegalStateException("Incomplete response");
                    return parseFinalReply(message.path("content"));
                }
            }
            throw new IllegalStateException("Tool limit");
        } catch (Exception ex) {
            // Provider bodies, credentials and user conversations must not enter logs/errors.
            throw new BaseException("AI 服务暂时不可用，请稍后重试或直接从菜单点餐");
        }
    }

    /** Some compatible providers return prose for greetings even when JSON is requested. */
    private JsonNode parseFinalReply(JsonNode content) throws java.io.IOException {
        if (!content.isTextual()) throw new IllegalStateException("Missing reply");
        String text = content.asText().trim();
        if (text.isEmpty() || text.length() > 4000) throw new IllegalStateException(
            "Invalid reply"
        );
        if (text.startsWith("```json") && text.endsWith("```")) {
            text = text.substring(7, text.length() - 3).trim();
        } else if (text.startsWith("```") && text.endsWith("```")) {
            text = text.substring(3, text.length() - 3).trim();
        }
        // Broken structured output must still fail; never infer dish IDs from prose.
        if (text.startsWith("{") || text.startsWith("[")) return json.readTree(text);
        if (text.isEmpty() || text.length() > 2000) throw new IllegalStateException(
            "Invalid reply"
        );
        com.fasterxml.jackson.databind.node.ObjectNode answer = json.createObjectNode();
        answer.put("reply", text);
        answer.putArray("dishIds");
        return answer;
    }
}
