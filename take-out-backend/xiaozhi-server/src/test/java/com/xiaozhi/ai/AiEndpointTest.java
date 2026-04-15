package com.xiaozhi.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.controller.user.AiAssistantController;
import com.xiaozhi.handler.GlobalExceptionHandler;
import com.xiaozhi.interceptor.JwtTokenUserInterceptor;
import com.xiaozhi.properties.JwtProperties;
import com.xiaozhi.utils.JwtUtil;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.data.redis.core.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AiEndpointTest {

    AiConversationService assistant = mock(AiConversationService.class);
    AiCartService cart = mock(AiCartService.class);
    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    ValueOperations<String, String> values = mock(ValueOperations.class);
    MockMvc mvc;
    String token;

    @BeforeEach
    void setup() {
        JwtTokenUserInterceptor interceptor = new JwtTokenUserInterceptor();
        ReflectionTestUtils.setField(
            interceptor,
            "loginSecurity",
            mock(com.xiaozhi.security.LoginSecurity.class)
        );
        JwtProperties properties = new JwtProperties();
        properties.setUserTokenName("authentication");
        properties.setUserSecretKey("test-secret-only");
        ReflectionTestUtils.setField(interceptor, "jwtProperties", properties);
        token = JwtUtil.createJWT(
            "test-secret-only",
            60000,
            new HashMap<>(Collections.singletonMap("userId", 42L))
        );
        when(redis.opsForValue()).thenReturn(values);
        mvc = MockMvcBuilders.standaloneSetup(new AiAssistantController(assistant, cart, redis))
            .addInterceptors(interceptor)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    }

    @AfterEach
    void cleanup() {
        BaseContext.removeCurrentId();
    }

    @Test
    void chatAndCartRequireAuthentication() throws Exception {
        for (String path : Arrays.asList("/user/ai/chat", "/user/ai/cart")) {
            mvc.perform(post(path).contentType("application/json").content("{}")).andExpect(
                status().isUnauthorized()
            );
        }
        mvc.perform(get("/user/ai/sessions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/user/ai/sessions/test/messages")).andExpect(status().isUnauthorized());
        mvc.perform(post("/user/ai/sessions").contentType("application/json").content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(delete("/user/ai/sessions/test")).andExpect(status().isUnauthorized());
        verifyNoInteractions(assistant, cart);
    }

    @Test
    void authenticatedChatClearsUserContextAndReleasesLock() throws Exception {
        when(
            values.setIfAbsent(eq("AI_CHAT_BUSY:42"), anyString(), any(java.time.Duration.class))
        ).thenReturn(true);
        when(assistant.chat(any())).thenReturn(Collections.singletonMap("reply", "你好"));
        mvc.perform(
            post("/user/ai/chat")
                .header("authentication", token)
                .contentType("application/json")
                .content("{\"message\":\"你好\"}")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(1));
        verify(redis).execute(any(org.springframework.data.redis.core.script.RedisScript.class),
            eq(Collections.singletonList("AI_CHAT_BUSY:42")), anyString());
        assertNull(BaseContext.getCurrentId());
    }

    @Test
    void busyRequestDoesNotCallProvider() throws Exception {
        when(
            values.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class))
        ).thenReturn(false);
        mvc.perform(
            post("/user/ai/chat")
                .header("authentication", token)
                .contentType("application/json")
                .content("{\"message\":\"你好\"}")
        ).andExpect(jsonPath("$.code").value(0));
        verifyNoInteractions(assistant);
        assertNull(BaseContext.getCurrentId());
    }
}
