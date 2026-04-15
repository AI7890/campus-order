package com.xiaozhi.controller.user;

import com.xiaozhi.ai.*;
import com.xiaozhi.context.BaseContext;
import com.xiaozhi.exception.BaseException;
import com.xiaozhi.result.Result;
import java.time.Duration;
import java.util.Map;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user/ai")
public class AiAssistantController {

    private final AiConversationService conversations;
    private final AiCartService cart;
    private final StringRedisTemplate redis;

    public AiAssistantController(
        AiConversationService conversations,
        AiCartService cart,
        StringRedisTemplate redis
    ) {
        this.conversations = conversations;
        this.cart = cart;
        this.redis = redis;
    }

    @PostMapping("/chat")
    public Result<Map<String, Object>> chat(@RequestBody AiChatRequest request) {
        if (BaseContext.getCurrentId() == null) throw new BaseException("请先登录");
        String key = "AI_CHAT_BUSY:" + BaseContext.getCurrentId();
        String owner = java.util.UUID.randomUUID().toString();
        if (
            !Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, owner, Duration.ofSeconds(120)))
        ) {
            throw new BaseException("上一条消息仍在处理中，请稍后再试");
        }
        try {
            return Result.success(conversations.chat(request));
        } finally {
            redis.execute(new org.springframework.data.redis.core.script.DefaultRedisScript<Long>(
                "if redis.call('get',KEYS[1]) == ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end",
                Long.class), java.util.Collections.singletonList(key), owner);
        }
    }

    @PostMapping("/sessions")
    public Result<Map<String, Object>> create(@RequestBody Map<String, String> body) {
        return Result.success(conversations.create(body.get("sessionId")));
    }

    @GetMapping("/sessions")
    public Result<Map<String, Object>> sessions(@RequestParam(required = false) Long before) {
        return Result.success(conversations.sessions(before));
    }

    @GetMapping("/sessions/{id}/messages")
    public Result<Map<String, Object>> messages(@PathVariable String id,
                                               @RequestParam(required = false) Long before) {
        return Result.success(conversations.messages(id, before));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<String> delete(@PathVariable String id) {
        conversations.delete(id);
        return Result.success("对话已删除");
    }

    @PostMapping("/cart")
    public Result<String> add(@RequestBody AiCartService.Selection selection) {
        cart.add(selection);
        return Result.success("已加入购物车");
    }
}
