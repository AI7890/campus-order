package com.xiaozhi.multishop;

import com.xiaozhi.result.Result;
import java.util.*;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 平台广告和店铺展示顺序；管理接口由开发者权限拦截器保护。 */
@RestController
public class ShopPromotionController {

    private final JdbcTemplate jdbc;

    public ShopPromotionController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Data
    public static class Banner {

        private Long id;
        private String title;
        private String image;
        private Long shopId;
        private Integer enabled;
        private Integer sortOrder;
    }

    @GetMapping("/user/banners")
    public Result<List<Map<String, Object>>> publicBanners() {
        return Result.success(
            jdbc.queryForList(
                "select b.id,b.title,coalesce(nullif(trim(b.image),''),s.image) as image,b.shop_id as shopId from shop_banner b join shop s on s.id=b.shop_id where b.enabled=1 and s.deleted=0 order by b.sort_order,b.id"
            )
        );
    }

    @GetMapping("/admin/shops/banners")
    public Result<List<Map<String, Object>>> banners() {
        return Result.success(
            jdbc.queryForList(
                "select b.id,b.title,b.image,b.shop_id as shopId,b.enabled,b.sort_order as sortOrder,s.image as shopImage,s.name as shopName,s.deleted as shopDeleted from shop_banner b left join shop s on s.id=b.shop_id order by b.sort_order,b.id"
            )
        );
    }

    @PostMapping("/admin/shops/banners")
    @Transactional
    public Result<Void> save(@RequestBody Banner b) {
        b.image = b.image == null ? "" : b.image.trim();
        if (
            b.title == null ||
            b.title.trim().isEmpty() ||
            b.title.length() > 80 ||
            b.image.length() > 1024 ||
            (!b.image.isEmpty() && !b.image.matches("(?i)^https?://[^\\s]+$")) ||
            b.shopId == null ||
            b.enabled == null ||
            (b.enabled != 0 && b.enabled != 1) ||
            b.sortOrder == null ||
            b.sortOrder < 0 ||
            b.sortOrder > 100000
        ) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请填写广告标题、有效图片地址、店铺与排序"
        );
        if (
            jdbc
                .queryForList(
                    "select id from shop where id=? and deleted=0 for update",
                    Long.class,
                    b.shopId
                )
                .isEmpty()
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "关联店铺已下架");
        if (b.id == null) jdbc.update(
            "insert into shop_banner(title,image,shop_id,enabled,sort_order) values(?,?,?,?,?)",
            b.title.trim(),
            b.image,
            b.shopId,
            b.enabled,
            b.sortOrder
        );
        else if (
            jdbc.update(
                "update shop_banner set title=?,image=?,shop_id=?,enabled=?,sort_order=? where id=?",
                b.title.trim(),
                b.image,
                b.shopId,
                b.enabled,
                b.sortOrder,
                b.id
            ) != 1
        ) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "广告不存在");
        return Result.success();
    }

    @DeleteMapping("/admin/shops/banners/{id}")
    public Result<Void> delete(@PathVariable long id) {
        jdbc.update("delete from shop_banner where id=?", id);
        return Result.success();
    }

    @PutMapping("/admin/shops/display-order")
    @Transactional
    public Result<Void> order(@RequestBody List<Long> ids) {
        List<Long> current = jdbc.queryForList(
            "select id from shop where deleted=0 order by id for update",
            Long.class
        );
        if (
            ids == null ||
            ids.contains(null) ||
            ids.size() != current.size() ||
            new HashSet<>(ids).size() != ids.size() ||
            !new HashSet<>(current).equals(new HashSet<>(ids))
        ) throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "店铺列表已变化，请刷新后重新排序"
        );
        for (int i = 0; i < ids.size(); i++) jdbc.update(
            "insert into shop_display_order(shop_id,sort_order) values(?,?) on duplicate key update sort_order=values(sort_order)",
            ids.get(i),
            i
        );
        return Result.success();
    }
}
