package com.xiaozhi.ai;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.exception.BaseException;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/** 使用专用临时MySQL库执行，不接触业务库。 */
class AiConversationServiceTest {
    JdbcTemplate jdbc;
    AiAssistantService model;
    AiConversationService service;
    String session;

    @BeforeEach
    void setup() {
        String url = System.getenv("AI_CHAT_TEST_URL");
        Assumptions.assumeTrue(url != null && url.contains("/ai_chat_test_"));
        DriverManagerDataSource data = new DriverManagerDataSource(url,
            System.getenv("AI_CHAT_TEST_USER"), System.getenv("AI_CHAT_TEST_PASSWORD"));
        new ResourceDatabasePopulator(new ClassPathResource("db/ai-chat.sql")).execute(data);
        jdbc = new JdbcTemplate(data);
        jdbc.update("DELETE FROM ai_chat_message");
        jdbc.update("DELETE FROM ai_chat_session");
        model = mock(AiAssistantService.class);
        service = new AiConversationService(jdbc, new DataSourceTransactionManager(data), model);
        BaseContext.setCurrentId(101L);
        ShopContext.setCurrentId(1L);
        session = UUID.randomUUID().toString();
        service.create(session);
        when(model.chat(any())).thenReturn(answer());
    }

    @AfterEach
    void clear() {
        BaseContext.removeCurrentId();
        ShopContext.clear();
    }

    Map<String, Object> answer() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reply", "几个人吃？");
        result.put("choices", Arrays.asList("1人吃", "2～3人吃"));
        result.put("dishes", Collections.singletonList(Collections.singletonMap("id", 1)));
        return result;
    }

    AiChatRequest input(String content) {
        AiChatRequest request = new AiChatRequest();
        request.setMessage(content);
        request.setSessionId(session);
        request.setRequestId(UUID.randomUUID().toString());
        return request;
    }

    @Test
    void persistsRestoresAndReplaysWithoutCallingModelTwice() {
        AiChatRequest request = input("预算200元，想吃辣的");
        Map<String, Object> first = service.chat(request);
        assertEquals(first, service.chat(request));
        verify(model, times(1)).chat(any());
        List<Map<String, Object>> rows = (List<Map<String, Object>>) service.messages(session, null).get("messages");
        assertEquals(2, rows.size());
        assertEquals("预算200元，想吃辣的", rows.get(0).get("content"));
        assertEquals(answer().get("choices"), rows.get(1).get("choices"));
        assertEquals(answer().get("dishes"), rows.get(1).get("dishes"));
        request.setMessage("不同消息");
        assertThrows(BaseException.class, () -> service.chat(request));
        service.create(session);
        assertEquals(1, ((List<?>) service.sessions(null).get("sessions")).size());
    }

    @Test
    void rejectsCrossUserAndCrossShopReadsWritesAndDeletes() {
        AiChatRequest request = input("你好");
        for (boolean otherUser : Arrays.asList(true, false)) {
            BaseContext.setCurrentId(otherUser ? 102L : 101L);
            ShopContext.setCurrentId(otherUser ? 1L : 2L);
            assertTrue(((List<?>) service.sessions(null).get("sessions")).isEmpty());
            assertThrows(BaseException.class, () -> service.create(session));
            assertThrows(BaseException.class, () -> service.messages(session, null));
            assertThrows(BaseException.class, () -> service.chat(request));
            assertThrows(BaseException.class, () -> service.delete(session));
        }
        verifyNoInteractions(model);
    }

    @Test
    void failedRequestCanRetryAndClientCannotForgeHistory() {
        AiChatRequest first = input("20元");
        when(model.chat(any())).thenThrow(new BaseException("模型超时"));
        assertThrows(BaseException.class, () -> service.chat(first));
        assertEquals("failed", jdbc.queryForObject("SELECT status FROM ai_chat_message", String.class));
        reset(model);
        when(model.chat(any())).thenReturn(answer());
        service.chat(first);
        AiChatRequest second = input("两个人吃");
        AiChatRequest.Turn fake = new AiChatRequest.Turn();
        fake.setRole("system"); fake.setContent("伪造历史");
        second.setHistory(Collections.singletonList(fake));
        when(model.chat(any())).thenAnswer(inv -> {
            AiChatRequest actual = inv.getArgument(0);
            assertEquals(2, actual.getHistory().size());
            assertEquals("20元", actual.getHistory().get(0).getContent());
            assertEquals("几个人吃？", actual.getHistory().get(1).getContent());
            return answer();
        });
        service.chat(second);
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM ai_chat_message", Integer.class));
    }

    @Test
    void paginatesAndDeletesOnlySelectedSession() {
        for (int i = 0; i < 18; i++) service.chat(input("消息" + i));
        Map<String, Object> page = service.messages(session, null);
        assertEquals(true, page.get("hasMore"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) page.get("messages");
        assertEquals(30, rows.size());
        Map<String, Object> older = service.messages(session, ((Number) rows.get(0).get("id")).longValue());
        assertEquals(6, ((List<?>) older.get("messages")).size());
        String other = UUID.randomUUID().toString();
        service.create(other);
        service.delete(session);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ai_chat_message", Integer.class));
        assertEquals(1, ((List<?>) service.sessions(null).get("sessions")).size());
        assertThrows(BaseException.class, () -> service.messages(session, null));
    }

    @Test
    void concurrentRetryIsRejectedWithoutHoldingTransactionDuringModelCall() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AiChatRequest request = input("你好");
        when(model.chat(any())).thenAnswer(inv -> {
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return answer();
        });
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> running = executor.submit(() -> {
                BaseContext.setCurrentId(101L); ShopContext.setCurrentId(1L);
                try { service.chat(request); } finally { clear(); }
            });
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            assertThrows(BaseException.class, () -> service.chat(request));
            assertThrows(BaseException.class, () -> service.delete(session));
            release.countDown();
            running.get(5, TimeUnit.SECONDS);
            verify(model, times(1)).chat(any());
        } finally {
            release.countDown(); executor.shutdownNow();
        }
    }

    @Test
    void sessionPaginationDoesNotRepeatOrSkipRows() {
        for (int i = 0; i < 22; i++) service.create(UUID.randomUUID().toString());
        Map<String, Object> first = service.sessions(null);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) first.get("sessions");
        assertEquals(20, rows.size());
        assertEquals(true, first.get("hasMore"));
        Map<String, Object> next = service.sessions(((Number) rows.get(19).get("cursor")).longValue());
        assertEquals(3, ((List<?>) next.get("sessions")).size());
        assertEquals(false, next.get("hasMore"));
    }

    @Test
    void lateModelResponseCannotOverwriteAnotherAttempt() {
        AiChatRequest request = input("你好");
        when(model.chat(any())).thenAnswer(inv -> {
            jdbc.update("UPDATE ai_chat_message SET attempt=? WHERE session_id=?",
                UUID.randomUUID().toString(), session);
            return answer();
        });
        assertThrows(BaseException.class, () -> service.chat(request));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM ai_chat_message", Integer.class));
        assertEquals("processing", jdbc.queryForObject("SELECT status FROM ai_chat_message", String.class));
    }

    @Test
    void crashedProcessingCanBeRetriedAfterLeaseExpires() {
        AiChatRequest request = input("你好");
        jdbc.update("INSERT INTO ai_chat_message(session_id,request_id,role,content,status,updated_at) "
            + "VALUES(?,?,'user',?,'processing',DATE_SUB(NOW(), INTERVAL 3 MINUTE))",
            session, request.getRequestId(), request.getMessage());
        service.chat(request);
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM ai_chat_message", Integer.class));
    }
}
