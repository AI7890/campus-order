package com.xiaozhi.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.xiaozhi.exception.BaseException;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class QwenClientTest {

    AiProperties props = new AiProperties();
    RestTemplate http = new RestTemplate();
    RestTemplateBuilder builder = new RestTemplateBuilder() {
        @Override
        public RestTemplate build() {
            return http;
        }

        @Override
        public RestTemplateBuilder setConnectTimeout(java.time.Duration d) {
            return this;
        }

        @Override
        public RestTemplateBuilder setReadTimeout(java.time.Duration d) {
            return this;
        }
    };

    @Test
    void missingKeyIsExplicit() {
        assertTrue(
            assertThrows(BaseException.class, () ->
                new QwenClient(props, builder).complete(
                    Collections.emptyList(),
                    Collections.emptyList(),
                    (name, args) -> null
                )
            )
                .getMessage()
                .contains("DASHSCOPE_API_KEY")
        );
    }

    @Test
    void usesQwenJsonModeAndParsesEnvelope() {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server
            .expect(requestTo("https://example.invalid/v1/chat/completions"))
            .andExpect(header("Authorization", "Bearer test-only"))
            .andExpect(jsonPath("$.model").value("qwen-plus"))
            .andExpect(jsonPath("$.enable_thinking").value(false))
            .andExpect(jsonPath("$.tool_choice").value("auto"))
            .andRespond(
                withSuccess(
                    "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"{\\\"reply\\\":\\\"你好\\\",\\\"dishIds\\\":[]}\"}}]}",
                    MediaType.APPLICATION_JSON
                )
            );
        assertEquals(
            "你好",
            new QwenClient(props, builder)
                .complete(Collections.emptyList(), Collections.emptyList(), (name, args) -> null)
                .path("reply")
                .asText()
        );
        server.verify();
    }

    @Test
    void providerErrorNeverLeaksBody() {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server
            .expect(anything())
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("sensitive-provider-response"));
        String message = assertThrows(BaseException.class, () ->
            new QwenClient(props, builder).complete(
                Collections.emptyList(),
                Collections.emptyList(),
                (name, args) -> null
            )
        ).getMessage();
        assertFalse(message.contains("sensitive"));
        server.verify();
    }

    @Test
    void timeoutHasActionableError() {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(anything()).andRespond(request -> {
            throw new java.net.SocketTimeoutException();
        });
        assertThrows(BaseException.class, () ->
            new QwenClient(props, builder).complete(
                Collections.emptyList(),
                Collections.emptyList(),
                (name, args) -> null
            )
        );
        server.verify();
    }

    @Test
    void executesToolAndReturnsResultWithMatchingCallId() throws Exception {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server
            .expect(anything())
            .andRespond(
                withSuccess(
                    "{\"choices\":[{\"finish_reason\":\"tool_calls\",\"message\":{\"role\":\"assistant\",\"content\":null,\"tool_calls\":[{\"id\":\"call1\",\"type\":\"function\",\"function\":{\"name\":\"get_shop_info\",\"arguments\":\"{}\"}}]}}]}",
                    MediaType.APPLICATION_JSON
                )
            );
        server
            .expect(anything())
            .andExpect(jsonPath("$.messages[1].tool_call_id").value("call1"))
            .andExpect(jsonPath("$.messages[1].role").value("tool"))
            .andRespond(
                withSuccess(
                    "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"{\\\"reply\\\":\\\"电话未提供\\\",\\\"dishIds\\\":[]}\"}}]}",
                    MediaType.APPLICATION_JSON
                )
            );
        List<Map<String, Object>> tools = Collections.singletonList(
            Collections.singletonMap("function", Collections.singletonMap("name", "get_shop_info"))
        );
        java.util.concurrent.atomic.AtomicInteger calls =
            new java.util.concurrent.atomic.AtomicInteger();
        assertEquals(
            "电话未提供",
            new QwenClient(props, builder)
                .complete(Collections.emptyList(), tools, (name, args) -> {
                    calls.incrementAndGet();
                    return Collections.singletonMap("phone", "");
                })
                .path("reply")
                .asText()
        );
        assertEquals(1, calls.get());
        server.verify();
    }

    @Test
    void unknownToolIsNeverExecuted() {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server
            .expect(anything())
            .andRespond(
                withSuccess(
                    "{\"choices\":[{\"finish_reason\":\"tool_calls\",\"message\":{\"tool_calls\":[{\"id\":\"x\",\"type\":\"function\",\"function\":{\"name\":\"execute_sql\",\"arguments\":\"{}\"}}]}}]}",
                    MediaType.APPLICATION_JSON
                )
            );
        assertThrows(BaseException.class, () ->
            new QwenClient(props, builder).complete(
                Collections.emptyList(),
                Collections.emptyList(),
                (name, args) -> {
                    fail("Unregistered tool must not execute");
                    return null;
                }
            )
        );
        server.verify();
    }

    @Test
    void acceptsPlainGreetingWithoutExecutingTools() throws Exception {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server
            .expect(anything())
            .andRespond(
                withSuccess(
                    "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"你好，我是小智外卖点餐助手。\"}}]}",
                    MediaType.APPLICATION_JSON
                )
            );
        com.fasterxml.jackson.databind.JsonNode answer = new QwenClient(props, builder).complete(
            Collections.emptyList(),
            Collections.emptyList(),
            (name, args) -> {
                fail("Greeting should not execute tools");
                return null;
            }
        );
        assertEquals("你好，我是小智外卖点餐助手。", answer.path("reply").asText());
        assertEquals(0, answer.path("dishIds").size());
        server.verify();
    }

    @Test
    void rejectsBrokenJsonRatherThanTreatingItAsProse() {
        props.setBaseUrl("https://example.invalid/v1");
        props.setApiKey("test-only");
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server
            .expect(anything())
            .andRespond(
                withSuccess(
                    "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":\"{broken\"}}]}",
                    MediaType.APPLICATION_JSON
                )
            );
        assertThrows(BaseException.class, () ->
            new QwenClient(props, builder).complete(
                Collections.emptyList(),
                Collections.emptyList(),
                (name, args) -> null
            )
        );
        server.verify();
    }
}
