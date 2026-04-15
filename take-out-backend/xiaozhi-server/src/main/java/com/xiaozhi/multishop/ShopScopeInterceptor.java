package com.xiaozhi.multishop;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.context.ShopContext;
import com.xiaozhi.security.ShopAccessPolicy;
import java.util.*;
import javax.servlet.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class ShopScopeInterceptor implements HandlerInterceptor {

    private final JdbcTemplate jdbc;
    private final ShopRegistry shops;

    public ShopScopeInterceptor(JdbcTemplate jdbc, ShopRegistry shops) {
        this.jdbc = jdbc;
        this.shops = shops;
    }

    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler)
        throws Exception {
        ShopContext.clear();
        String path = req.getRequestURI();
        try {
            Long user = BaseContext.getCurrentId();
            if (user == null) {
                res.setStatus(401);
                return false;
            }
            String header = req.getHeader("X-Shop-Id");
            Long selected = header == null || header.trim().isEmpty() ? null : Long.valueOf(header);
            if (path.startsWith("/admin/")) {
                List<Map<String, Object>> records = jdbc.queryForList(
                    "select role,shop_id from employee where id=? and status=1",
                    user
                );
                if (records.size() != 1) throw new SecurityException("账号已停用");
                Map<String, Object> row = records.get(0);
                String role = String.valueOf(row.get("role"));
                Long bound =
                    row.get("shop_id") == null ? null : ((Number) row.get("shop_id")).longValue();
                if ("MERCHANT".equals(role)) {
                    if (bound == null) throw new SecurityException("账号未绑定店铺");
                    shops.get(bound);
                }
                if (
                    path.startsWith("/admin/shops") ||
                    (path.startsWith("/admin/employee") && !path.endsWith("/logout"))
                ) ShopAccessPolicy.requireDeveloper(role);
                if (
                    path.equals("/admin/common/upload") ||
                    path.startsWith("/admin/session") ||
                    path.startsWith("/admin/shops") ||
                    path.startsWith("/admin/employee")
                ) return true;
                selected = ShopAccessPolicy.resolveShop(role, bound, selected);
            } else {
                ShopContext.setUser(user);
                if (
                    path.equals("/user/shops") ||
                    path.equals("/user/banners") ||
                    path.equals("/user/all-orders") ||
                    path.equals("/user/user/logout") ||
                    path.equals("/user/user/profile") ||
                    path.startsWith("/user/addressBook")
                ) return true;
                if (selected == null || selected <= 0) throw new SecurityException("请先选择店铺");
            }
            shops.get(selected);
            ShopContext.setCurrentId(selected);
            return true;
        } catch (Exception ex) {
            ShopContext.clear();
            res.setStatus(403);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"code\":0,\"msg\":\"无权访问该店铺，请重新选择店铺或登录\"}");
            return false;
        }
    }

    public void afterCompletion(
        HttpServletRequest req,
        HttpServletResponse res,
        Object handler,
        Exception ex
    ) {
        ShopContext.clear();
    }
}
