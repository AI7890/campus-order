package com.xiaozhi.multishop;

import com.xiaozhi.context.ShopContext;
import com.xiaozhi.entity.Shop;
import com.xiaozhi.exception.BaseException;
import java.util.List;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ShopRegistry {

    private final JdbcTemplate jdbc;

    public ShopRegistry(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Shop get(long id) {
        List<Shop> shops = jdbc.query(
            "select * from shop where id=? and deleted=0",
            new BeanPropertyRowMapper<>(Shop.class),
            id
        );
        if (shops.isEmpty()) throw new BaseException("店铺不存在或已下架");
        return shops.get(0);
    }

    public Shop current() {
        return get(ShopContext.requiredId());
    }

    public void requireOpen() {
        if (!Integer.valueOf(1).equals(current().getStatus())) throw new BaseException(
            "店铺休息中，暂时无法下单或加购"
        );
    }

    public void setStatus(int status) {
        if (status != 0 && status != 1) throw new BaseException("营业状态无效");
        jdbc.update(
            "update shop set status=? where id=? and deleted=0",
            status,
            ShopContext.requiredId()
        );
    }

    public List<Shop> list() {
        return jdbc.query(
            "select s.* from shop s left join shop_display_order o on o.shop_id=s.id where s.deleted=0 order by coalesce(o.sort_order,2147483647),s.id",
            new BeanPropertyRowMapper<>(Shop.class)
        );
    }

    public List<Long> ids() {
        return jdbc.queryForList("select id from shop where deleted=0", Long.class);
    }
}
