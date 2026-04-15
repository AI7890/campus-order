package com.xiaozhi.multishop;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.entity.Shop;
import com.xiaozhi.result.Result;
import com.xiaozhi.security.ShopAccessPolicy;
import java.util.List;
import java.util.Map;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 平台店铺管理。必须与完整的业务隔离迁移一起启用。 */
@RestController
@RequestMapping("/admin/shops")
public class ShopManagementController {

    private final JdbcTemplate jdbc;

    public ShopManagementController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private void developer() {
        Long id = BaseContext.getCurrentId();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        List<String> roles = jdbc.queryForList(
            "select role from employee where id=? and status=1",
            String.class,
            id
        );
        if (roles.size() != 1 || !ShopAccessPolicy.DEVELOPER.equals(roles.get(0))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅开发者可管理店铺和商户账号");
        }
    }

    @GetMapping
    public Result<List<Shop>> list() {
        developer();
        return Result.success(
            jdbc.query(
                "select s.* from shop s left join shop_display_order o on o.shop_id=s.id where s.deleted=0 order by coalesce(o.sort_order,2147483647),s.id",
                new BeanPropertyRowMapper<>(Shop.class)
            )
        );
    }

    private void validate(Shop shop) {
        if (
            shop.getName() == null ||
            shop.getName().trim().isEmpty() ||
            shop.getName().length() > 80
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写不超过80字的店铺名称");
        if (
            shop.getAddress() == null ||
            shop.getAddress().trim().isEmpty() ||
            shop.getAddress().length() > 255
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写店铺地址");
        if (
            shop.getStatus() == null || (shop.getStatus() != 0 && shop.getStatus() != 1)
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "营业状态无效");
        if (
            shop.getLongitude() == null ||
            shop.getLatitude() == null ||
            Math.abs(shop.getLongitude().doubleValue()) > 180 ||
            Math.abs(shop.getLatitude().doubleValue()) > 90
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写有效经纬度");
        if (
            (shop.getPhone() != null && shop.getPhone().length() > 32) ||
            (shop.getDescription() != null && shop.getDescription().length() > 500) ||
            (shop.getImage() != null && shop.getImage().length() > 1024)
        ) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "店铺资料超过长度限制");
    }

    private String value(String s) {
        return s == null ? "" : s.trim();
    }

    @PostMapping
    public Result<Void> create(@RequestBody Shop shop) {
        developer();
        validate(shop);
        jdbc.update(
            "insert into shop(name,image,description,phone,address,longitude,latitude,status) values(?,?,?,?,?,?,?,?)",
            shop.getName().trim(),
            value(shop.getImage()),
            value(shop.getDescription()),
            value(shop.getPhone()),
            shop.getAddress().trim(),
            shop.getLongitude(),
            shop.getLatitude(),
            shop.getStatus()
        );
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Shop shop) {
        developer();
        validate(shop);
        int changed = jdbc.update(
            "update shop set name=?,image=?,description=?,phone=?,address=?,longitude=?,latitude=?,status=? where id=? and deleted=0",
            shop.getName().trim(),
            value(shop.getImage()),
            value(shop.getDescription()),
            value(shop.getPhone()),
            shop.getAddress().trim(),
            shop.getLongitude(),
            shop.getLatitude(),
            shop.getStatus(),
            id
        );
        if (changed == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "店铺不存在");
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Result<Void> delete(@PathVariable Long id) {
        developer();
        List<Long> shops = jdbc.queryForList(
            "select id from shop where id=? and deleted=0 for update",
            Long.class,
            id
        );
        if (shops.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "店铺不存在");
        Integer pending = jdbc.queryForObject(
            "select count(*) from orders where shop_id=? and status in (1,2,3,4)",
            Integer.class,
            id
        );
        if (pending != null && pending > 0) return Result.error(
            "店铺还有未完成订单，请处理后再删除"
        );
        jdbc.update("update shop set deleted=1,status=0 where id=?", id);
        jdbc.update("update employee set status=0 where shop_id=? and role='MERCHANT'", id);
        return Result.success();
    }

    @Data
    public static class MerchantInput {

        private String username;
        private String name;
        private String password;
        private String phone;
    }

    @GetMapping("/{id}/merchants")
    public Result<List<Map<String, Object>>> merchants(@PathVariable Long id) {
        developer();
        return Result.success(
            jdbc.queryForList(
                "select id,username,name,phone,status,shop_id,role from employee where role='MERCHANT' and shop_id=?",
                id
            )
        );
    }

    @PutMapping("/{id}/merchants/{merchantId}/status")
    public Result<Void> merchantStatus(
        @PathVariable Long id,
        @PathVariable Long merchantId,
        @RequestBody Map<String, Integer> input
    ) {
        developer();
        Integer status = input.get("status");
        if (status == null || (status != 0 && status != 1)) return Result.error("状态无效");
        int rows = jdbc.update(
            "update employee set status=? where id=? and shop_id=? and role='MERCHANT' and exists (select 1 from shop where id=? and deleted=0)",
            status,
            merchantId,
            id,
            id
        );
        return rows == 1 ? Result.success() : Result.error("商户不存在或店铺已删除");
    }

    @PostMapping("/{id}/merchants")
    @Transactional
    public Result<Void> createMerchant(@PathVariable Long id, @RequestBody MerchantInput input) {
        developer();
        List<Long> shops = jdbc.queryForList(
            "select id from shop where id=? and deleted=0 for update",
            Long.class,
            id
        );
        if (shops.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "店铺不存在");
        if (
            input.getUsername() == null ||
            !input.getUsername().matches("[A-Za-z0-9_]{3,32}") ||
            input.getName() == null ||
            input.getName().trim().isEmpty() ||
            input.getName().length() > 32 ||
            input.getPassword() == null ||
            input.getPassword().length() < 8 ||
            input.getPassword().length() > 72 ||
            (input.getPhone() != null && !input.getPhone().matches("[0-9]{0,11}"))
        ) throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "请填写有效账号、姓名、手机号和8至72位密码"
        );
        Integer count = jdbc.queryForObject(
            "select count(*) from employee where username=?",
            Integer.class,
            input.getUsername()
        );
        if (count != null && count > 0) return Result.error("账号已存在");
        // 与现有登录校验兼容；独立密码算法升级需同时迁移存量账号。
        String hash = com.xiaozhi.security.PasswordHash.hash(input.getPassword());
        jdbc.update(
            "insert into employee(username,name,password,phone,sex,id_number,status,role,shop_id,create_time,update_time,create_user,update_user) values(?,?,?,?,'','',1,'MERCHANT',?,now(),now(),?,?)",
            input.getUsername(),
            input.getName().trim(),
            hash,
            value(input.getPhone()),
            id,
            BaseContext.getCurrentId(),
            BaseContext.getCurrentId()
        );
        return Result.success();
    }
}
