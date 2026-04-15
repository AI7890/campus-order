package com.xiaozhi.security;

import com.xiaozhi.exception.BaseException;
import io.jsonwebtoken.Claims;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class LoginSecurity {

    private final StringRedisTemplate redis;
    private final JdbcTemplate jdbc;

    public LoginSecurity(StringRedisTemplate redis, JdbcTemplate jdbc) {
        this.redis = redis;
        this.jdbc = jdbc;
    }

    public void attempt(String key, int limit) {
        Long n = redis.execute(
            new DefaultRedisScript<Long>(
                "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],300) end; return n",
                Long.class
            ),
            Collections.singletonList("auth:rate:" + PasswordHash.stamp(key))
        );
        if (n != null && n > limit) throw new BaseException("登录尝试过多，请5分钟后重试");
    }

    public void check(String token, Claims claims, boolean admin) {
        if (
            Boolean.TRUE.equals(redis.hasKey("auth:revoked:" + PasswordHash.stamp(token)))
        ) throw new BaseException("登录已失效");
        if (admin) {
            String password = jdbc.queryForObject(
                "select password from employee where id=? and status=1",
                String.class,
                claims.get("empId")
            );
            if (!PasswordHash.stamp(password).equals(claims.get("pwdv"))) throw new BaseException(
                "请重新登录"
            );
        }
    }

    public void revoke(String token, Claims claims) {
        long ttl = claims.getExpiration().getTime() - System.currentTimeMillis();
        if (ttl > 0) redis
            .opsForValue()
            .set("auth:revoked:" + PasswordHash.stamp(token), "1", ttl, TimeUnit.MILLISECONDS);
    }
}
