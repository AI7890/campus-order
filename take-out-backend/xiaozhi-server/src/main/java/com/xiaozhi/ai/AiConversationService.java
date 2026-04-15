package com.xiaozhi.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaozhi.context.BaseContext;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.exception.BaseException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** MySQL 是聊天记录的正式来源；模型调用在短事务之外执行。 */
@Service
public class AiConversationService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final AiAssistantService assistant;
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    public AiConversationService(JdbcTemplate jdbc, PlatformTransactionManager manager,
                                 AiAssistantService assistant) {
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(manager);
        this.assistant = assistant;
    }

    private Long user() {
        Long id = BaseContext.getCurrentId();
        if (id == null) throw new BaseException("请先登录");
        return id;
    }

    private void validId(String id) {
        if (id == null || !id.matches("[a-fA-F0-9-]{36}")) {
            throw new BaseException("对话编号无效，请重新打开对话");
        }
    }

    private void own(String id, boolean lock) {
        validId(id);
        List<Long> rows = jdbc.queryForList(
            "SELECT sequence_id FROM ai_chat_session WHERE id=? AND user_id=? AND shop_id=?"
                + (lock ? " FOR UPDATE" : ""), Long.class, id, user(), ShopContext.requiredId());
        if (rows.isEmpty()) throw new BaseException("对话不存在或无权访问");
    }

    public Map<String, Object> create(String id) {
        validId(id);
        return transactions.execute(tx -> {
            // 重复创建请求只保留原会话，不改变其归属或标题。
            jdbc.update("INSERT INTO ai_chat_session(id,user_id,shop_id) VALUES(?,?,?) "
                + "ON DUPLICATE KEY UPDATE id=id", id, user(), ShopContext.requiredId());
            own(id, false);
            return Collections.singletonMap("sessionId", id);
        });
    }

    public Map<String, Object> sessions(Long before) {
        long cursor = before == null ? Long.MAX_VALUE : before;
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT id,sequence_id AS `cursor`,title,created_at AS createdAt "
                + "FROM ai_chat_session WHERE user_id=? AND shop_id=? AND sequence_id<? "
                + "ORDER BY sequence_id DESC LIMIT 21", user(), ShopContext.requiredId(), cursor);
        boolean more = rows.size() > 20;
        if (more) rows.remove(20);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessions", rows);
        result.put("hasMore", more);
        return result;
    }

    public Map<String, Object> messages(String id, Long before) {
        own(id, false);
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT id,request_id AS requestId,role,content,payload,status,created_at AS createdAt,"
                + "(status='processing' AND updated_at < DATE_SUB(NOW(3), INTERVAL 120 SECOND)) AS expired "
                + "FROM ai_chat_message WHERE session_id=? AND id<? ORDER BY id DESC LIMIT 31",
            id, before == null ? Long.MAX_VALUE : before);
        boolean more = rows.size() > 30;
        if (more) rows.remove(30);
        Collections.reverse(rows);
        for (Map<String, Object> row : rows) {
            Object payload = row.remove("payload");
            if (payload != null) {
                Map<String, Object> answer = decode(payload.toString());
                row.put("dishes", answer.getOrDefault("dishes", Collections.emptyList()));
                row.put("choices", answer.getOrDefault("choices", Collections.emptyList()));
            }
            Object expired = row.remove("expired");
            if (Boolean.TRUE.equals(expired) || "1".equals(String.valueOf(expired))) row.put("status", "failed");
            row.put("failed", "failed".equals(row.get("status")));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("messages", rows);
        result.put("hasMore", more);
        return result;
    }

    public void delete(String id) {
        transactions.execute(tx -> {
            own(id, true);
            ensureIdle(id);
            jdbc.update("DELETE FROM ai_chat_session WHERE id=? AND user_id=? AND shop_id=?",
                id, user(), ShopContext.requiredId());
            return null;
        });
    }

    private void ensureIdle(String id) {
        Integer busy = jdbc.queryForObject("SELECT COUNT(*) FROM ai_chat_message "
            + "WHERE session_id=? AND status='processing' "
            + "AND updated_at >= DATE_SUB(NOW(3), INTERVAL 120 SECOND)", Integer.class, id);
        if (busy != null && busy > 0) throw new BaseException("消息仍在处理中，请稍后刷新");
    }

    public Map<String, Object> chat(AiChatRequest request) {
        if (request == null || request.getMessage() == null || request.getMessage().trim().isEmpty()
            || request.getMessage().length() > 1000) throw new BaseException("请输入1至1000字的需求");
        validId(request.getSessionId());
        validId(request.getRequestId());
        String id = request.getSessionId();
        String requestId = request.getRequestId();
        String content = request.getMessage().trim();
        String attempt = UUID.randomUUID().toString();
        Map<String, Object> replay = transactions.execute(tx -> {
            own(id, true);
            List<Map<String, Object>> previous = jdbc.queryForList(
                "SELECT content,status FROM ai_chat_message WHERE session_id=? AND request_id=? AND role='user'",
                id, requestId);
            if (!previous.isEmpty()) {
                if (!content.equals(previous.get(0).get("content"))) throw new BaseException("请求编号已用于其他消息");
                if ("completed".equals(previous.get(0).get("status"))) {
                    return decode(jdbc.queryForObject("SELECT payload FROM ai_chat_message "
                        + "WHERE session_id=? AND request_id=? AND role='assistant'", String.class, id, requestId));
                }
                Long latest = jdbc.queryForObject("SELECT COUNT(*) FROM ai_chat_message WHERE session_id=? "
                    + "AND role='user' AND id>(SELECT id FROM ai_chat_message WHERE session_id=? AND request_id=? AND role='user')",
                    Long.class, id, id, requestId);
                if (latest != null && latest > 0) throw new BaseException("这条消息之后已有新对话，请重新发送需求");
            }
            ensureIdle(id);
            jdbc.update("UPDATE ai_chat_message SET status='failed',updated_at=NOW(3) "
                + "WHERE session_id=? AND status='processing'", id);
            if (previous.isEmpty()) {
                jdbc.update("INSERT INTO ai_chat_message(session_id,request_id,role,content,status,attempt) "
                    + "VALUES(?,?,'user',?,'processing',?)", id, requestId, content, attempt);
            } else {
                jdbc.update("UPDATE ai_chat_message SET status='processing',attempt=?,updated_at=NOW(3) "
                    + "WHERE session_id=? AND request_id=? AND role='user'", attempt, id, requestId);
            }
            jdbc.update("UPDATE ai_chat_session SET title=IF(title='新对话',?,title),updated_at=NOW(3) WHERE id=?",
                content.substring(0, Math.min(40, content.length())), id);
            return null;
        });
        if (replay != null) return replay;
        try {
            // 不信任客户端传入的历史；只使用当前会话已成功保存的最近10条消息。
            List<AiChatRequest.Turn> history = jdbc.query("SELECT role,content FROM ai_chat_message "
                + "WHERE session_id=? AND status='completed' ORDER BY id DESC LIMIT 10", (rs, n) -> {
                    AiChatRequest.Turn turn = new AiChatRequest.Turn();
                    turn.setRole(rs.getString("role"));
                    turn.setContent(rs.getString("content"));
                    return turn;
                }, id);
            Collections.reverse(history);
            AiChatRequest input = new AiChatRequest();
            input.setMessage(content);
            input.setHistory(history);
            Map<String, Object> answer = new LinkedHashMap<>(assistant.chat(input));
            answer.put("sessionId", id);
            answer.put("requestId", requestId);
            String payload = encode(answer);
            transactions.execute(tx -> {
                own(id, true);
                int changed = jdbc.update("UPDATE ai_chat_message SET status='completed',updated_at=NOW(3) "
                    + "WHERE session_id=? AND request_id=? AND role='user' AND status='processing' AND attempt=?",
                    id, requestId, attempt);
                if (changed != 1) throw new BaseException("本次请求已失效，请刷新聊天记录");
                jdbc.update("INSERT INTO ai_chat_message(session_id,request_id,role,content,payload,status) "
                    + "VALUES(?,?,'assistant',?,?,'completed')", id, requestId, answer.get("reply"), payload);
                jdbc.update("UPDATE ai_chat_session SET updated_at=NOW(3) WHERE id=?", id);
                return null;
            });
            return answer;
        } catch (RuntimeException ex) {
            jdbc.update("UPDATE ai_chat_message SET status='failed',updated_at=NOW(3) "
                + "WHERE session_id=? AND request_id=? AND role='user' AND status='processing' AND attempt=?",
                id, requestId, attempt);
            throw ex;
        }
    }

    private String encode(Map<String, Object> value) {
        try { return json.writeValueAsString(value); }
        catch (Exception ex) { throw new BaseException("聊天记录保存失败，请重试"); }
    }

    private Map<String, Object> decode(String value) {
        try { return json.readValue(value, new TypeReference<Map<String, Object>>() {}); }
        catch (Exception ex) { throw new BaseException("聊天记录读取失败，请稍后重试"); }
    }
}
