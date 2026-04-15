package com.xiaozhi.multishop;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.entity.Shop;
import com.xiaozhi.result.Result;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
public class ShopDirectoryController {

    private final ShopRegistry shops;
    private final JdbcTemplate jdbc;

    public ShopDirectoryController(ShopRegistry shops, JdbcTemplate jdbc) {
        this.shops = shops;
        this.jdbc = jdbc;
    }

    @GetMapping("/user/shops")
    public Result<List<Shop>> list() {
        return Result.success(shops.list());
    }

    // 跨店订单仅按当前登录用户查询，不接受客户端传入用户身份。
    @GetMapping("/user/all-orders")
    public Result<Map<String, Object>> allOrders(@RequestParam(defaultValue = "1") int page) {
        if (
            page < 1 || page > 100000
        ) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.BAD_REQUEST,
            "页码无效"
        );
        Long user = BaseContext.getCurrentId();
        List<Map<String, Object>> rows = jdbc.queryForList(
            "select o.id,o.number,o.status,o.amount,date_format(o.order_time,'%Y-%m-%d %H:%i') as orderTime,o.shop_id as shopId,coalesce(s.name,'已下架店铺') as shopName from orders o left join shop s on s.id=o.shop_id where o.user_id=? order by o.order_time desc,o.id desc limit 20 offset ?",
            user,
            (page - 1) * 20
        );
        for (Map<String, Object> row : rows)
            row.put(
                "items",
                jdbc.queryForList(
                    "select d.name,d.number,d.amount,d.dish_flavor as dishFlavor from order_detail d join orders o on o.id=d.order_id where o.id=? and o.user_id=? order by d.id",
                    row.get("id"),
                    user
                )
            );
        Map<String, Object> data = new HashMap<>();
        data.put("records", rows);
        data.put(
            "total",
            jdbc.queryForObject("select count(*) from orders where user_id=?", Long.class, user)
        );
        return Result.success(data);
    }

    @PutMapping("/admin/session/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        String old = body.get("oldPassword"),
            next = body.get("newPassword");
        if (
            old == null || next == null || next.length() < 8 || next.length() > 72
        ) return Result.error("新密码须为8至72位");
        String previous = jdbc.queryForObject(
            "select password from employee where id=? and status=1",
            String.class,
            BaseContext.getCurrentId()
        );
        if (!com.xiaozhi.security.PasswordHash.matches(old, previous)) return Result.error(
            "原密码不正确"
        );
        String hash = com.xiaozhi.security.PasswordHash.hash(next);
        int changed = jdbc.update(
            "update employee set password=?,update_time=now() where id=? and password=? and status=1",
            hash,
            BaseContext.getCurrentId(),
            previous
        );
        return changed == 1 ? Result.success() : Result.error("原密码不正确");
    }

    @GetMapping("/admin/session")
    public Result<Map<String, Object>> session() {
        Map<String, Object> me = jdbc.queryForMap(
            "select id,name,username,role,shop_id as shopId from employee where id=? and status=1",
            BaseContext.getCurrentId()
        );
        Object id = me.get("shopId");
        me.put(
            "shops",
            "DEVELOPER".equals(me.get("role"))
                ? shops.list()
                : Collections.singletonList(shops.get(((Number) id).longValue()))
        );
        return Result.success(me);
    }
}
