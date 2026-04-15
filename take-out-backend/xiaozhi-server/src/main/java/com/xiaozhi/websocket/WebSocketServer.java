package com.xiaozhi.websocket;

import com.alibaba.fastjson.JSONObject;
import com.xiaozhi.constant.JwtClaimsConstant;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.properties.JwtProperties;
import com.xiaozhi.security.ShopAccessPolicy;
import com.xiaozhi.utils.JwtUtil;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import javax.websocket.*;
import javax.websocket.server.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 连接建立后必须发送令牌和店铺编号；通知前重新检查数据库权限。 */
@Component
@ServerEndpoint("/ws/{sid}")
public class WebSocketServer {

    private static com.xiaozhi.security.LoginSecurity loginSecurity;

    @Autowired
    public void setLoginSecurity(com.xiaozhi.security.LoginSecurity value) {
        loginSecurity = value;
    }

    private static JdbcTemplate jdbc;
    private static JwtProperties jwt;
    private static final Map<Session, JSONObject> clients = new ConcurrentHashMap<>();

    @Autowired
    public void setJdbc(JdbcTemplate value) {
        jdbc = value;
    }

    @Autowired
    public void setJwt(JwtProperties value) {
        jwt = value;
    }

    @OnOpen
    public void onOpen(Session session) {
        session.setMaxIdleTimeout(1800000);
    }

    private long validate(JSONObject auth) {
        loginSecurity.check(
            auth.getString("token"),
            JwtUtil.parseJWT(jwt.getAdminSecretKey(), auth.getString("token")),
            true
        );
        long id = Long.parseLong(
            JwtUtil.parseJWT(jwt.getAdminSecretKey(), auth.getString("token"))
                .get(JwtClaimsConstant.EMP_ID)
                .toString()
        );
        Map<String, Object> emp = jdbc.queryForMap(
            "select role,shop_id from employee where id=? and status=1",
            id
        );
        Long bound = emp.get("shop_id") == null ? null : ((Number) emp.get("shop_id")).longValue();
        Long shop = ShopAccessPolicy.resolveShop(
            String.valueOf(emp.get("role")),
            bound,
            auth.getLong("shopId")
        );
        if (
            jdbc.queryForObject(
                "select count(*) from shop where id=? and deleted=0",
                Integer.class,
                shop
            ) != 1
        ) throw new SecurityException();
        return shop;
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            JSONObject auth = JSONObject.parseObject(message);
            validate(auth);
            clients.put(session, auth);
        } catch (Exception ex) {
            close(session);
        }
    }

    @OnClose
    public void onClose(Session session) {
        clients.remove(session);
    }

    private void close(Session session) {
        clients.remove(session);
        try {
            session.close();
        } catch (Exception ignored) {}
    }

    public void sendToAllClient(String message) {
        Long shop;
        try {
            shop = ShopContext.requiredId();
        } catch (IllegalStateException ex) {
            return;
        }
        for (Map.Entry<Session, JSONObject> c : clients.entrySet())
            try {
                if (validate(c.getValue()) == shop.longValue()) c.getKey()
                    .getAsyncRemote()
                    .sendText(message);
            } catch (Exception ex) {
                close(c.getKey());
            }
    }
}
